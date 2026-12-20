package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.ApproveExpenseClaimByManagerCommand;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface ApproveExpenseClaimByManagerUseCase {

    void approveByManager(ApproveExpenseClaimByManagerCommand command);
}
