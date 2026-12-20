package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.CreateExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface CreateExpenseClaimUseCase {

    ExpenseClaimId create(CreateExpenseClaimCommand command);
}
