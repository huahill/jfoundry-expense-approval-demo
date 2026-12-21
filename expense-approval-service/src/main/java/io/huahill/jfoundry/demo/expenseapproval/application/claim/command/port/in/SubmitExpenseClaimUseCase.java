package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface SubmitExpenseClaimUseCase {

    void submit(SubmitExpenseClaimCommand command);
}
