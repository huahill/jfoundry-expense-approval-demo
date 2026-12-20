package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.RejectExpenseClaimCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface RejectExpenseClaimUseCase {

    void reject(RejectExpenseClaimCommand command);
}
