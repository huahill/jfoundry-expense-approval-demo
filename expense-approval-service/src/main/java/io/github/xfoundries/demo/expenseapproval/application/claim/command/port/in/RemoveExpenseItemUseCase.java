package io.github.xfoundries.demo.expenseapproval.application.claim.command.port.in;

import io.github.xfoundries.demo.expenseapproval.application.claim.command.RemoveExpenseItemCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface RemoveExpenseItemUseCase {

    void removeItem(RemoveExpenseItemCommand command);
}
