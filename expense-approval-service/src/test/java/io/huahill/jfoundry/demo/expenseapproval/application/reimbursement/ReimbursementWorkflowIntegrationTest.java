package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.AddExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.CreateExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.SubmitExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.AddExpenseItemCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.ApproveExpenseClaimByManagerCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.CreateExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.SubmitExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.PaymentResultProjector;
import io.huahill.jfoundry.demo.boot.ExpenseApprovalApplication;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.support.PostgreSqlIntegrationTest;
import io.huahill.jfoundry.demo.expenseapproval.support.WorkflowSnapshots;
import io.huahill.jfoundry.application.workflow.WorkflowEngine;
import io.huahill.jfoundry.application.workflow.WorkflowRuntime;
import io.huahill.jfoundry.application.workflow.WorkflowSnapshot;
import io.huahill.jfoundry.domain.workflow.TaskStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/// Runs the reimbursement workflow against the engine with its JDBC store. The auto-configured
/// worker stays off so that each test decides when the engine may run a step.
@SpringBootTest(
        classes = ExpenseApprovalApplication.class,
        properties = "expense-approval.reimbursement.payment-result-timeout=PT2S")
class ReimbursementWorkflowIntegrationTest extends PostgreSqlIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-07-13T08:00:00Z");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final Duration STEP = Duration.ofMillis(50);

    @Autowired CreateExpenseClaimCommandHandler createClaim;
    @Autowired AddExpenseItemCommandHandler addItem;
    @Autowired SubmitExpenseClaimCommandHandler submitClaim;
    @Autowired ApproveExpenseClaimByManagerCommandHandler approveByManager;
    @Autowired PaymentResultProjector projector;
    @Autowired ReimbursementOperations reimbursementOperations;
    @Autowired WorkflowEngine engine;

    private final List<RuntimeException> workerFailures = new CopyOnWriteArrayList<>();
    private WorkflowRuntime worker;

    @AfterEach
    void stopWorker() {
        if (worker != null) {
            worker.close();
        }
        assertThat(workerFailures).isEmpty();
    }

    @Test
    void approvedClaimIsSettledAfterItsPaymentResultArrives() throws Exception {
        ExpenseClaimId claimId = approveClaim("employee-settled", "800.00");

        // The final approval started the reimbursement; nothing has run yet.
        assertThat(reimbursement(claimId).workflowStatus()).isEqualTo("WAITING");

        // The worker runs the wait step, which arms the asynchronous wait.
        dispatchUntil(claimId, () -> awaitStatus(claimId) == TaskStatus.WAITING_ASYNC);

        // The payment result continues the wait step inside the projector's transaction.
        assertThat(projector.projectPaid(paidEvent("event-settled", claimId))).isTrue();
        assertThat(awaitStatus(claimId)).isEqualTo(TaskStatus.SUCCEEDED);
        assertThat(taskStatus(claimId, ReimbursementPlan.SETTLE_TASK)).isEqualTo(TaskStatus.WAITING);

        // The worker runs the settlement, which writes the reimbursement record.
        dispatchUntil(claimId, () -> "SUCCEEDED".equals(reimbursement(claimId).workflowStatus()));

        ReimbursementRecord settled = reimbursement(claimId);
        assertThat(settled.outcome()).isEqualTo(PaymentOutcome.PAID);
        assertThat(settled.settledAt()).isNotNull();
        assertThat(taskStatus(claimId, ReimbursementPlan.SETTLE_TASK)).isEqualTo(TaskStatus.SUCCEEDED);
    }

    @Test
    void paymentResultThatArrivesBeforeTheWaitIsArmedIsPickedUpByTheWaitStep() throws Exception {
        ExpenseClaimId claimId = approveClaim("employee-early", "900.00");

        // The engine is not waiting yet, so it keeps no signal; the payment projection keeps the result.
        assertThat(projector.projectPaid(paidEvent("event-early", claimId))).isTrue();
        assertThat(awaitStatus(claimId)).isEqualTo(TaskStatus.WAITING);

        dispatchUntil(claimId, () -> "SUCCEEDED".equals(reimbursement(claimId).workflowStatus()));

        ReimbursementRecord settled = reimbursement(claimId);
        assertThat(settled.outcome()).isEqualTo(PaymentOutcome.PAID);
        assertThat(settled.settledAt()).isNotNull();
    }

    @Test
    void failedPaymentSettlesTheReimbursementWithItsOutcome() throws Exception {
        ExpenseClaimId claimId = approveClaim("employee-failed", "400.00");
        dispatchUntil(claimId, () -> awaitStatus(claimId) == TaskStatus.WAITING_ASYNC);

        assertThat(projector.projectFailed(EventEnvelope.create(
                "event-failed", "ReimbursementPaymentFailed", 1, NOW, claimId.value(), "approval-event",
                claimId.value(), new ReimbursementPaymentFailedV1(
                        claimId.value(), "LIMIT", "Payment limit exceeded", NOW)))).isTrue();

        dispatchUntil(claimId, () -> "SUCCEEDED".equals(reimbursement(claimId).workflowStatus()));

        // The wait step succeeded because a result arrived; the outcome is business data of the settlement.
        assertThat(reimbursement(claimId).outcome()).isEqualTo(PaymentOutcome.FAILED);
        assertThat(reimbursement(claimId).settledAt()).isNotNull();
    }

    @Test
    void paymentWaitThatTimesOutFailsTheReimbursementUntilItIsRestarted() throws Exception {
        ExpenseClaimId claimId = approveClaim("employee-timeout", "500.00");
        // A started worker also expires waits that reached their deadline.
        worker().start(Duration.ofMillis(100));
        awaitUntil(claimId, () -> awaitStatus(claimId) == TaskStatus.WAITING_ASYNC);

        awaitUntil(claimId, () -> "FAILED".equals(reimbursement(claimId).workflowStatus()));
        assertThat(awaitStatus(claimId)).isEqualTo(TaskStatus.TIMED_OUT);
        assertThat(reimbursement(claimId).settledAt()).isNull();

        // An operator confirmed that the payment processor paid nothing, so the wait starts over.
        reimbursementOperations.restartPaymentWait(claimId);
        assertThat(projector.projectPaid(paidEvent("event-after-restart", claimId))).isTrue();

        awaitUntil(claimId, () -> "SUCCEEDED".equals(reimbursement(claimId).workflowStatus()));
        ReimbursementRecord settled = reimbursement(claimId);
        assertThat(settled.outcome()).isEqualTo(PaymentOutcome.PAID);
        assertThat(settled.settledAt()).isNotNull();
    }

    private ExpenseClaimId approveClaim(String claimant, String amount) {
        ApprovalActor employee = new ApprovalActor(UserId.of(claimant), ApprovalRole.EMPLOYEE);
        ExpenseClaimId claimId = createClaim.create(
                new CreateExpenseClaimCommand(employee, "Team dinner", UUID.randomUUID().toString()));
        addItem.addItem(new AddExpenseItemCommand(
                employee, claimId, LocalDate.of(2026, 7, 10), ExpenseCategory.TRAVEL,
                new BigDecimal(amount), "Taxi", "receipt-1"));
        submitClaim.submit(new SubmitExpenseClaimCommand(employee, claimId));
        // An amount within the finance threshold is finally approved by the manager.
        approveByManager.approveByManager(
                new ApproveExpenseClaimByManagerCommand(new ApprovalActor(UserId.of("manager-1"), ApprovalRole.MANAGER), claimId));
        return claimId;
    }

    private EventEnvelope<ReimbursementPaidV1> paidEvent(String eventId, ExpenseClaimId claimId) {
        return EventEnvelope.create(
                eventId, "ReimbursementPaid", 1, NOW, claimId.value(), "approval-event",
                claimId.value(), new ReimbursementPaidV1(claimId.value(), "payment-" + eventId, NOW));
    }

    private ReimbursementRecord reimbursement(ExpenseClaimId claimId) {
        return reimbursementOperations.find(claimId).orElseThrow();
    }

    private TaskStatus awaitStatus(ExpenseClaimId claimId) {
        return taskStatus(claimId, ReimbursementPlan.AWAIT_PAYMENT_RESULT_TASK);
    }

    private TaskStatus taskStatus(ExpenseClaimId claimId, String task) {
        return snapshot(claimId).tasks().get(task).status();
    }

    private WorkflowSnapshot snapshot(ExpenseClaimId claimId) {
        return WorkflowSnapshots.read(engine, reimbursement(claimId).workflowId());
    }

    private WorkflowRuntime worker() {
        if (worker == null) {
            worker = new WorkflowRuntime(engine, "reimbursement-test", 4, workerFailures::add);
        }
        return worker;
    }

    /// Lets the worker run one step after the other until the condition holds.
    private void dispatchUntil(ExpenseClaimId claimId, BooleanSupplier done) {
        awaitUntil(claimId, () -> {
            worker().dispatch();
            return done.getAsBoolean();
        });
    }

    private void awaitUntil(ExpenseClaimId claimId, BooleanSupplier done) {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!done.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError(
                        "The reimbursement workflow did not reach the expected state in time: " + state(claimId));
            }
            try {
                Thread.sleep(STEP);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(interrupted);
            }
        }
    }

    private String state(ExpenseClaimId claimId) {
        WorkflowSnapshot snapshot = snapshot(claimId);
        return snapshot.workflow().status() + " " + snapshot.tasks().entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue().status()
                        + (entry.getValue().attempts().isEmpty() ? ""
                                : "/" + entry.getValue().latest().certainty()
                                + "/" + entry.getValue().latest().detail()))
                .toList() + " worker failures=" + workerFailures;
    }
}
