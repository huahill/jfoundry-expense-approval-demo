package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface UpdateExpenseItemUseCase {

    void updateItem(UpdateExpenseItemCommand command);
}
