package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class SubmitExpenseClaimCommandHandler implements SubmitExpenseClaimUseCase {

    private final ExpenseClaimCommandSupport support;

    public SubmitExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        this.support = support;
    }

    @Override
    @CommandHandler
    public void submit(SubmitExpenseClaimCommand command) {
        support.inTransaction(() -> {
            support.requireRole(command.actor(), ApprovalRole.EMPLOYEE);
            ExpenseClaim claim = support.load(command.claimId());
            claim.submit(support.actorId(command.actor()), support.now());
            support.save(claim);
            return null;
        });
    }
}
