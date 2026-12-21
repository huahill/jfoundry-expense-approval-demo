package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.WithdrawExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.WithdrawExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class WithdrawExpenseClaimCommandHandler implements WithdrawExpenseClaimUseCase {

    private final ExpenseClaimCommandSupport support;

    public WithdrawExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        this.support = support;
    }

    @Override
    @CommandHandler
    public void withdraw(WithdrawExpenseClaimCommand command) {
        support.inTransaction(() -> {
            support.requireRole(command.actor(), ApprovalRole.EMPLOYEE);
            ExpenseClaim claim = support.load(command.claimId());
            claim.withdraw(support.actorId(command.actor()), support.now());
            support.save(claim);
            return null;
        });
    }
}
