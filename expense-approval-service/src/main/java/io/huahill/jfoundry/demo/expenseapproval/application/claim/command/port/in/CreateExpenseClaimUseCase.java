package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.view.ClaimId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface CreateExpenseClaimUseCase {

    ClaimId create(CreateExpenseClaimCommand command);
}
