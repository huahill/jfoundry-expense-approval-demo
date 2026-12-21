package io.huahill.jfoundry.demo.expenseapproval.adapter.in.workflow;

import java.util.Objects;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementPlan;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementTasks;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementWait.Pending;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementWait.ResultAvailable;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.application.workflow.Handlers;
import io.huahill.jfoundry.application.workflow.TaskResult;
import io.huahill.jfoundry.domain.workflow.ContextKey;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;

/// Translates between the workflow engine and the application's reimbursement steps.
@PrimaryAdapter
@Component
public class ReimbursementTaskHandlers {

    private static final ContextKey<String> CLAIM_ID = ContextKey.stringKey(ReimbursementPlan.CLAIM_ID);

    private final ReimbursementTasks tasks;

    public ReimbursementTaskHandlers(ReimbursementTasks tasks) {
        this.tasks = Objects.requireNonNull(tasks);
    }

    /// The one `Handlers` bean of the application; the engine auto-configuration steps back when
    /// it exists. The task service must not reach the engine through this bean graph, or the engine
    /// could not be created.
    @Bean
    public Handlers workflowHandlers() {
        return handlers();
    }

    /// One handler per task code of the reimbursement definition.
    public Handlers handlers() {
        Handlers handlers = new Handlers();
        handlers.register(ReimbursementPlan.AWAIT_PAYMENT_RESULT_HANDLER, context -> {
            ClaimId claimId = ClaimId.of(context.context().require(CLAIM_ID));
            return switch (tasks.awaitPaymentResult(claimId)) {
                // A result that is already there completes the step without an asynchronous wait.
                case ResultAvailable available -> TaskResult.success();
                // Otherwise the step ends in a wait that the engine parks until a signal or a timeout.
                case Pending pending ->
                        TaskResult.await(ReimbursementPlan.PAYMENT_SYSTEM, claimId.value(), pending.timeout());
            };
        });
        handlers.register(ReimbursementPlan.SETTLE_HANDLER, context -> {
            tasks.settle(ClaimId.of(context.context().require(CLAIM_ID)));
            return TaskResult.success();
        });
        return handlers;
    }
}
