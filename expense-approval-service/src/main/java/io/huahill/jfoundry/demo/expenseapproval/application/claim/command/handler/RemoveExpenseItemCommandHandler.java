package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RemoveExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RemoveExpenseItemUseCase;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class RemoveExpenseItemCommandHandler implements RemoveExpenseItemUseCase {

    private final ExpenseClaimCommandSupport support;

    public RemoveExpenseItemCommandHandler(ExpenseClaimCommandSupport support) {
        this.support = support;
    }

    @Override
    @CommandHandler
    public void removeItem(RemoveExpenseItemCommand command) {
        support.inTransaction(() -> {
            support.requireRole(command.actor(), ApprovalRole.EMPLOYEE);
            ExpenseClaim claim = support.load(command.claimId());
            claim.removeItem(support.actorId(command.actor()), ExpenseItemId.of(command.itemId().value()), support.now());
            support.save(claim);
            return null;
        });
    }
}
