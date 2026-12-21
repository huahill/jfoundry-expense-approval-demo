package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ItemId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface AddExpenseItemUseCase {

    ItemId addItem(AddExpenseItemCommand command);
}
