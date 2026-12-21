package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalCoordinator;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class ApproveExpenseClaimByFinanceCommandHandler implements ApproveExpenseClaimByFinanceUseCase {

    private final FinalApprovalCoordinator coordinator;

    public ApproveExpenseClaimByFinanceCommandHandler(FinalApprovalCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    @Override
    @CommandHandler
    public void approveByFinance(ApproveExpenseClaimByFinanceCommand command) {
        coordinator.approveByFinance(command);
    }
}
