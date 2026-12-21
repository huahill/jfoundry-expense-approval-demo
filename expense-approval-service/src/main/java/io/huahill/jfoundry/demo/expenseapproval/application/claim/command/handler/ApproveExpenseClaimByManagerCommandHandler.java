package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalCoordinator;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class ApproveExpenseClaimByManagerCommandHandler implements ApproveExpenseClaimByManagerUseCase {

    private final FinalApprovalCoordinator coordinator;

    public ApproveExpenseClaimByManagerCommandHandler(FinalApprovalCoordinator coordinator) {
        this.coordinator = coordinator;
    }

    @Override
    @CommandHandler
    public void approveByManager(ApproveExpenseClaimByManagerCommand command) {
        coordinator.approveByManager(command);
    }
}
