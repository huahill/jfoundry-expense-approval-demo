package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.ApproveExpenseClaimByFinanceCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface ApproveExpenseClaimByFinanceUseCase {

    void approveByFinance(ApproveExpenseClaimByFinanceCommand command);
}
