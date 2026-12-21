package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RejectExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RejectExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.RejectionReason;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class RejectExpenseClaimCommandHandler implements RejectExpenseClaimUseCase {

    private final ExpenseClaimCommandSupport support;

    public RejectExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        this.support = support;
    }

    @Override
    @CommandHandler
    public void reject(RejectExpenseClaimCommand command) {
        support.inTransaction(() -> {
            ExpenseClaim claim = support.load(command.claimId());
            ApprovalRole requiredRole = requiredRole(claim.state());
            support.requireRole(command.actor(), requiredRole);
            claim.reject(
                    support.actorId(command.actor()), RejectionReason.of(command.reason()), support.now());
            support.save(claim);
            return null;
        });
    }

    private static ApprovalRole requiredRole(ClaimState state) {
        return switch (state) {
            case PENDING_MANAGER -> ApprovalRole.MANAGER;
            case PENDING_FINANCE -> ApprovalRole.FINANCE;
            default -> throw new InvalidArgumentException("Expense claim is not waiting for approval");
        };
    }
}
