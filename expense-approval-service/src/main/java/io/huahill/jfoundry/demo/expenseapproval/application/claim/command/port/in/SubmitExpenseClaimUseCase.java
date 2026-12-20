package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.SubmitExpenseClaimCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface SubmitExpenseClaimUseCase {

    void submit(SubmitExpenseClaimCommand command);
}
