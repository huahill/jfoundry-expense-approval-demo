package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface ApproveExpenseClaimByFinanceUseCase {

    void approveByFinance(ApproveExpenseClaimByFinanceCommand command);
}
