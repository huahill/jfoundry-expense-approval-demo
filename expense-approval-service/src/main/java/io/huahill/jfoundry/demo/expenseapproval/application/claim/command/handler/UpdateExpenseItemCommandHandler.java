package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.UpdateExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.UpdateExpenseItemUseCase;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItem;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class UpdateExpenseItemCommandHandler implements UpdateExpenseItemUseCase {

    private final ExpenseClaimCommandSupport support;

    public UpdateExpenseItemCommandHandler(ExpenseClaimCommandSupport support) {
        this.support = support;
    }

    @Override
    @CommandHandler
    public void updateItem(UpdateExpenseItemCommand command) {
        support.inTransaction(() -> {
            support.requireRole(command.actor(), ApprovalRole.EMPLOYEE);
            ExpenseClaim claim = support.load(command.claimId());
            ExpenseItem item = new ExpenseItem(
                    ExpenseItemId.of(command.itemId().value()),
                    command.expenseDate(),
                    ExpenseCategory.valueOf(command.category().name()),
                    Money.positiveCny(command.amount()),
                    command.description(),
                    command.receiptReference());
            claim.updateItem(support.actorId(command.actor()), item, support.now());
            support.save(claim);
            return null;
        });
    }
}
