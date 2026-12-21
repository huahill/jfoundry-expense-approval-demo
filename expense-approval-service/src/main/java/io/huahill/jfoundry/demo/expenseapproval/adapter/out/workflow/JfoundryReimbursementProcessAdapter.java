package io.huahill.jfoundry.demo.expenseapproval.adapter.out.workflow;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementPlan;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.ReimbursementRecord;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.transaction.TransactionOptions;
import io.huahill.jfoundry.application.transaction.TransactionPropagation;
import io.huahill.jfoundry.application.transaction.TransactionRunner;
import io.huahill.jfoundry.application.workflow.SignalResult;
import io.huahill.jfoundry.application.workflow.WorkflowEngine;
import io.huahill.jfoundry.application.workflow.WorkflowSnapshot;
import io.huahill.jfoundry.domain.workflow.ContextKey;
import io.huahill.jfoundry.domain.workflow.Recovery;
import io.huahill.jfoundry.domain.workflow.Task;
import io.huahill.jfoundry.domain.workflow.TaskStatus;
import io.huahill.jfoundry.domain.workflow.WorkflowContext;
import io.huahill.jfoundry.domain.workflow.WorkflowDefinition;
import io.huahill.jfoundry.domain.workflow.WorkflowDefinition.ReplayPolicy;
import io.huahill.jfoundry.domain.workflow.WorkflowDefinition.TaskPolicy;
import io.huahill.jfoundry.domain.workflow.WorkflowDefinition.TaskTransactionMode;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static io.huahill.jfoundry.domain.workflow.WorkflowDefinition.sequence;
import static io.huahill.jfoundry.domain.workflow.WorkflowDefinition.task;
import static java.lang.System.Logger;
import static java.lang.System.Logger.Level;

/// Runs the reimbursement of an approved claim on the jFoundry workflow engine. The business record
/// of each reimbursement stays in the record store; this adapter only controls the workflow.
@SecondaryAdapter
@Repository
public class JfoundryReimbursementProcessAdapter
        extends AbstractPersistenceAdapter
        implements ReimbursementProcessPort {

    private static final Logger LOG = System.getLogger(JfoundryReimbursementProcessAdapter.class.getName());
    private static final int SIGNAL_RETRIES = 50;
    private static final Duration SIGNAL_RETRY_DELAY = Duration.ofMillis(100);
    private static final int READ_RETRIES = 20;

    private static final ContextKey<String> CLAIM_ID = ContextKey.stringKey(ReimbursementPlan.CLAIM_ID);

    /// Reads and checks run in their own transaction: a read that the store rejects must not mark
    /// the caller's transaction for rollback, and after a commit Spring still binds the committed
    /// transaction's resources to the thread, which a joining call would write to without a commit
    /// of its own.
    private static final TransactionOptions OWN_TRANSACTION =
            TransactionOptions.builder().propagation(TransactionPropagation.REQUIRES_NEW).build();

    /// The settlement step writes the reimbursement record in the transaction that also completes
    /// its task, so a failed write rolls back together with the task result.
    private static final TaskPolicy SETTLE_IN_TASK_TRANSACTION = new TaskPolicy(
            TaskTransactionMode.LOCAL, ReplayPolicy.FORBID_REPLAY, 1, Duration.ZERO, false, Duration.ZERO);

    /// The reimbursement plan: wait for the payment result, then settle. The wait step keeps the
    /// default `INDEPENDENT` mode because it only decides; the engine owns the wait.
    private static final WorkflowDefinition DEFINITION = new WorkflowDefinition(
            ReimbursementPlan.DEFINITION_CODE,
            sequence("reimbursement",
                    task(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK, ReimbursementPlan.AWAIT_PAYMENT_RESULT_HANDLER),
                    task(ReimbursementPlan.SETTLE_TASK, ReimbursementPlan.SETTLE_HANDLER)
                            .withPolicy(SETTLE_IN_TASK_TRANSACTION)),
            1);

    private final WorkflowEngine engine;
    private final ReimbursementRecordPort records;
    private final TransactionRunner transactions;

    public JfoundryReimbursementProcessAdapter(
            WorkflowEngine engine, ReimbursementRecordPort records, TransactionRunner transactions) {
        this.engine = Objects.requireNonNull(engine);
        this.records = Objects.requireNonNull(records);
        this.transactions = Objects.requireNonNull(transactions);
    }

    @Override
    public void start(ExpenseClaimId claimId, Instant approvedAt) {
        modify(() -> {
            // submit joins the approval transaction: the claim, the workflow and the record commit together.
            String workflowId = engine.submit(DEFINITION, WorkflowContext.empty().with(CLAIM_ID, claimId.value()));
            records.start(claimId, workflowId, approvedAt);
        });
    }

    @Override
    public void signalPaymentResult(ExpenseClaimId claimId, PaymentOutcome outcome) {
        modify(() -> records.find(claimId).ifPresent(entry -> {
            SignalResult result = signal(entry.workflowId(), outcome);
            if (result != SignalResult.ACCEPTED && result != SignalResult.ALREADY_APPLIED) {
                signalAgainAfterCommit(entry.workflowId(), outcome);
            }
        }));
    }

    @Override
    public void restartPaymentWait(ExpenseClaimId claimId) {
        modify(() -> {
            String workflowId = records.find(claimId).orElseThrow(() ->
                    new IllegalStateException("No reimbursement started for claim " + claimId.value())).workflowId();
            WorkflowSnapshot snapshot = snapshot(workflowId);
            // The operator verified that no payment happened, which is the evidence the engine needs to
            // run an unknown outcome again. Any other failed step is simply repeated.
            Map<String, Recovery> evidence = new HashMap<>();
            snapshot.tasks().forEach((key, step) -> {
                if (step.status().failed()) {
                    evidence.put(key, key.equals(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK)
                            ? Recovery.CONFIRMED_NOT_EXECUTED : Recovery.RETRY);
                }
            });
            engine.resume(workflowId, evidence);
        });
    }

    @Override
    public Optional<ReimbursementRecord> find(ExpenseClaimId claimId) {
        return query(() -> records.find(claimId).map(entry -> new ReimbursementRecord(
                ClaimId.of(claimId.value()),
                entry.workflowId(),
                snapshot(entry.workflowId()).workflow().status().name(),
                entry.outcome(),
                entry.settledAt())));
    }

    /// Reads the workflow in its own transaction. The store reads it in several statements and
    /// rejects a read that overlapped a write; which exception reports that depends on the statement
    /// that saw the change, so any failed read is repeated. The own transaction keeps a repeated
    /// read from marking the caller's transaction for rollback.
    private WorkflowSnapshot snapshot(String workflowId) {
        RuntimeException rejected = null;
        for (int attempt = 0; attempt < READ_RETRIES; attempt++) {
            try {
                return transactions.call(OWN_TRANSACTION, () -> engine.find(workflowId).orElseThrow());
            } catch (RuntimeException failure) {
                rejected = failure;
            }
        }
        throw rejected;
    }

    /// Signals the attempt that currently owns the payment wait. The engine keeps no early signal:
    /// it answers `NOT_READY` while the wait step is running and `STALE` while the step has not
    /// started, has restarted without being claimed again, or is already past the wait.
    private SignalResult signal(String workflowId, PaymentOutcome outcome) {
        Task wait = snapshot(workflowId).tasks().get(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK);
        String token = wait.attempts().isEmpty() ? null : wait.latest().id();
        return engine.signal(workflowId, ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK, token,
                TaskStatus.SUCCEEDED, outcome.name());
    }

    /// The engine kept the signal because the wait was not armed. The payment projection shows the
    /// result only after the surrounding transaction commits, so whether the signal is still needed
    /// is decided after that commit.
    private void signalAgainAfterCommit(String workflowId, PaymentOutcome outcome) {
        Runnable again = () -> signalAgain(workflowId, outcome);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    again.run();
                }
            });
        } else {
            again.run();
        }
    }

    /// A wait step that is running may have read the projection before the result was visible. It
    /// arms its wait afterwards, so the signal is repeated until then. A step that has not started
    /// reads the result itself when it starts, and any other state is past the wait.
    private void signalAgain(String workflowId, PaymentOutcome outcome) {
        try {
            for (int attempt = 0; attempt < SIGNAL_RETRIES; attempt++) {
                TaskStatus status = transactions.call(OWN_TRANSACTION, () -> snapshot(workflowId)
                        .tasks().get(ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK).status());
                if (status == TaskStatus.WAITING_ASYNC) {
                    transactions.call(OWN_TRANSACTION, () -> signal(workflowId, outcome));
                    return;
                }
                if (status != TaskStatus.RUNNING) {
                    return;
                }
                Thread.sleep(SIGNAL_RETRY_DELAY);
            }
            LOG.log(Level.WARNING,
                    "The payment wait of workflow {0} is still running; its payment result stays in the projection",
                    workflowId);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException failure) {
            LOG.log(Level.WARNING, "Repeating the payment result signal failed", failure);
        }
    }
}
