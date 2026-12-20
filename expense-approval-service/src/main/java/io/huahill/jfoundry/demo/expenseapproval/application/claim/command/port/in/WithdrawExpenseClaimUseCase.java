package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.WithdrawExpenseClaimCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface WithdrawExpenseClaimUseCase {

    void withdraw(WithdrawExpenseClaimCommand command);
}
