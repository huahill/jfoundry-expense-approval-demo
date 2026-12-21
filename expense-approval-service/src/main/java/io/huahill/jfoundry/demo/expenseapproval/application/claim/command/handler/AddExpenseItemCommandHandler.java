package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.AddExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.AddExpenseItemUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItem;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class AddExpenseItemCommandHandler implements AddExpenseItemUseCase {

    private final ExpenseClaimCommandSupport support;

    public AddExpenseItemCommandHandler(ExpenseClaimCommandSupport support) {
        this.support = support;
    }

    @Override
    @CommandHandler
    public ItemId addItem(AddExpenseItemCommand command) {
        return support.inTransaction(() -> {
            support.requireRole(command.actor(), ApprovalRole.EMPLOYEE);
            ExpenseClaim claim = support.load(command.claimId());
            ExpenseItem item = new ExpenseItem(
                    ExpenseItemId.generate(),
                    command.expenseDate(),
                    ExpenseCategory.valueOf(command.category().name()),
                    Money.positiveCny(command.amount()),
                    command.description(),
                    command.receiptReference());
            claim.addItem(support.actorId(command.actor()), item, support.now());
            support.save(claim);
            return ItemId.of(item.id().value());
        });
    }
}
