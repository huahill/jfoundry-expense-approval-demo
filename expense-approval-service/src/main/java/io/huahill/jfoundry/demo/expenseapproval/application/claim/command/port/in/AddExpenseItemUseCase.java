package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.AddExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface AddExpenseItemUseCase {

    ExpenseItemId addItem(AddExpenseItemCommand command);
}
