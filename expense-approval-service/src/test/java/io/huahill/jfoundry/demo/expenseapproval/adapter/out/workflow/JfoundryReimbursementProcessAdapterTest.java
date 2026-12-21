package io.huahill.jfoundry.demo.expenseapproval.adapter.out.workflow;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementEntry;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementPlan;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionOptions;
import io.huahill.jfoundry.application.transaction.TransactionRunner;
import io.huahill.jfoundry.application.workflow.SignalResult;
import io.huahill.jfoundry.application.workflow.WorkflowEngine;
import io.huahill.jfoundry.application.workflow.WorkflowSnapshot;
import io.huahill.jfoundry.domain.workflow.OutcomeCertainty;
import io.huahill.jfoundry.domain.workflow.Recovery;
import io.huahill.jfoundry.domain.workflow.Task;
import io.huahill.jfoundry.domain.workflow.TaskStatus;
import io.huahill.jfoundry.domain.workflow.Workflow;
import io.huahill.jfoundry.domain.workflow.WorkflowDefinition;
import io.huahill.jfoundry.domain.workflow.WorkflowDefinition.Step;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static io.huahill.jfoundry.domain.workflow.WorkflowDefinition.sequence;
import static io.huahill.jfoundry.domain.workflow.WorkflowDefinition.task;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/// The engine keeps no signal that arrives before a wait is armed. These cases pin down when the
/// adapter repeats a signal and what evidence it hands the engine on a restart.
@ExtendWith(MockitoExtension.class)
class JfoundryReimbursementProcessAdapterTest {

    private static final Instant NOW = Instant.parse("2026-07-13T08:00:00Z");
    private static final Duration LEASE = Duration.ofSeconds(60);
    private static final String WORKFLOW_ID = "wf-1";
    private static final ExpenseClaimId CLAIM_ID = ExpenseClaimId.of("claim-1");

    private static final Step AWAIT_STEP =
            task(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK, ReimbursementPlan.AWAIT_PAYMENT_RESULT_HANDLER);
    private static final Step SETTLE_STEP =
            task(ReimbursementPlan.SETTLE_TASK, ReimbursementPlan.SETTLE_HANDLER);

    @Mock WorkflowEngine engine;
    @Mock ReimbursementRecordPort records;

    private JfoundryReimbursementProcessAdapter process;

    @BeforeEach
    void setUp() {
        process = new JfoundryReimbursementProcessAdapter(engine, records, new TransactionRunner() {
            @Override
            public <T> T call(TransactionOptions options, TransactionCallback<T> callback) {
                return callback.execute();
            }
        });
        lenient().when(records.find(CLAIM_ID)).thenReturn(Optional.of(entry()));
    }

    @Test
    void startSubmitsTheWorkflowAndRecordsItWithTheReturnedId() {
        when(engine.submit(any(), any())).thenReturn(WORKFLOW_ID);

        process.start(CLAIM_ID, NOW);

        verify(records).start(CLAIM_ID, WORKFLOW_ID, NOW);
    }

    @Test
    void repeatsAnEarlySignalOnceTheRunningWaitStepArmedItsWait() {
        givenSnapshots(snapshot(runningAwait()), snapshot(armedAwait()));
        when(engine.signal(eq(WORKFLOW_ID), eq(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK),
                eq("attempt-1"), eq(TaskStatus.SUCCEEDED), eq("PAID")))
                .thenReturn(SignalResult.NOT_READY, SignalResult.ACCEPTED);

        process.signalPaymentResult(CLAIM_ID, PaymentOutcome.PAID);

        verify(engine, times(2)).signal(eq(WORKFLOW_ID), any(), any(), any(), any());
    }

    @Test
    void repeatsASignalWhenTheWaitStepStartedBetweenTheReadAndTheSignal() {
        // The engine saw the step running while the adapter had just read it as waiting.
        givenSnapshots(snapshot(Task.create("task-1", AWAIT_STEP)), snapshot(runningAwait()),
                snapshot(armedAwait()));
        when(engine.signal(eq(WORKFLOW_ID), eq(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK),
                isNull(), eq(TaskStatus.SUCCEEDED), eq("PAID")))
                .thenReturn(SignalResult.NOT_READY);
        when(engine.signal(eq(WORKFLOW_ID), eq(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK),
                eq("attempt-1"), eq(TaskStatus.SUCCEEDED), eq("PAID")))
                .thenReturn(SignalResult.ACCEPTED);

        process.signalPaymentResult(CLAIM_ID, PaymentOutcome.PAID);

        verify(engine, times(2)).signal(eq(WORKFLOW_ID), any(), any(), any(), any());
    }

    @Test
    void leavesASignalToTheWaitStepThatHasNotStartedYet() {
        givenSnapshots(snapshot(Task.create("task-1", AWAIT_STEP)));
        when(engine.signal(eq(WORKFLOW_ID), eq(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK),
                isNull(), eq(TaskStatus.SUCCEEDED), eq("PAID")))
                .thenReturn(SignalResult.NOT_READY);

        process.signalPaymentResult(CLAIM_ID, PaymentOutcome.PAID);

        // The wait step reads the payment projection when it starts, so it finds the result itself.
        verify(engine, times(1)).signal(eq(WORKFLOW_ID), any(), any(), any(), any());
    }

    @Test
    void leavesASignalToARestartedWaitThatWasNotClaimedAgain() {
        Task restartedWait = armedAwait().expire(NOW.plusSeconds(2))
                .recover(Recovery.CONFIRMED_NOT_EXECUTED, NOW);
        assertThat(restartedWait.status()).isEqualTo(TaskStatus.WAITING);
        givenSnapshots(snapshot(restartedWait));
        when(engine.signal(eq(WORKFLOW_ID), eq(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK),
                eq("attempt-1"), eq(TaskStatus.SUCCEEDED), eq("PAID")))
                .thenReturn(SignalResult.STALE);

        process.signalPaymentResult(CLAIM_ID, PaymentOutcome.PAID);

        // The engine answers STALE for a waiting task with an earlier attempt; the step still starts later.
        verify(engine, times(1)).signal(eq(WORKFLOW_ID), any(), any(), any(), any());
    }

    @Test
    void ignoresThePaymentResultOfAClaimWithoutReimbursement() {
        when(records.find(CLAIM_ID)).thenReturn(Optional.empty());

        process.signalPaymentResult(CLAIM_ID, PaymentOutcome.PAID);

        verifyNoInteractions(engine);
    }

    @Test
    void restartHandsTheEngineTheOperatorEvidenceForTheTimedOutWait() {
        Task timedOutWait = Task.create("task-1", AWAIT_STEP)
                .claim("attempt-1", "worker-1", NOW, LEASE)
                .await("attempt-1", "worker-1", NOW, ReimbursementPlan.PAYMENT_SYSTEM, CLAIM_ID.value(),
                        Duration.ofSeconds(1))
                .expire(NOW.plusSeconds(2));
        Task failedSettlement = Task.create("task-2", SETTLE_STEP)
                .claim("attempt-2", "worker-1", NOW, LEASE)
                .fail("attempt-2", "worker-1", NOW, "LOCAL_HANDLER_FAILED", false, OutcomeCertainty.CONFIRMED);
        assertThat(timedOutWait.status()).isEqualTo(TaskStatus.TIMED_OUT);
        assertThat(failedSettlement.status()).isEqualTo(TaskStatus.FAILED);
        givenSnapshots(snapshot(timedOutWait, failedSettlement));

        process.restartPaymentWait(CLAIM_ID);

        // An unknown outcome needs the operator's confirmation; a known local failure is simply repeated.
        verify(engine).resume(WORKFLOW_ID, Map.of(
                ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK, Recovery.CONFIRMED_NOT_EXECUTED,
                ReimbursementPlan.SETTLE_TASK, Recovery.RETRY));
    }

    /// The engine answers each read with the next snapshot and keeps repeating the last one.
    private void givenSnapshots(WorkflowSnapshot... snapshots) {
        AtomicInteger reads = new AtomicInteger();
        when(engine.find(WORKFLOW_ID)).thenAnswer(invocation -> Optional.of(
                snapshots[Math.min(reads.getAndIncrement(), snapshots.length - 1)]));
    }

    private static WorkflowSnapshot snapshot(Task await) {
        return snapshot(await, Task.create("task-2", SETTLE_STEP));
    }

    private static WorkflowSnapshot snapshot(Task await, Task settle) {
        Workflow workflow = Workflow.submit(WORKFLOW_ID, new WorkflowDefinition(
                ReimbursementPlan.DEFINITION_CODE, sequence("reimbursement", AWAIT_STEP, SETTLE_STEP), 1));
        return new WorkflowSnapshot(workflow, 1, Map.of(AWAIT_STEP.key(), await, SETTLE_STEP.key(), settle),
                Map.of(), List.of());
    }

    private static Task runningAwait() {
        return Task.create("task-1", AWAIT_STEP).claim("attempt-1", "worker-1", NOW, LEASE);
    }

    /// The running step read no result and armed its wait on the payment processor.
    private static Task armedAwait() {
        Task armed = runningAwait().await("attempt-1", "worker-1", NOW, ReimbursementPlan.PAYMENT_SYSTEM,
                CLAIM_ID.value(), Duration.ofSeconds(1));
        assertThat(armed.status()).isEqualTo(TaskStatus.WAITING_ASYNC);
        return armed;
    }

    private static ReimbursementEntry entry() {
        return new ReimbursementEntry(WORKFLOW_ID, null, null);
    }
}
