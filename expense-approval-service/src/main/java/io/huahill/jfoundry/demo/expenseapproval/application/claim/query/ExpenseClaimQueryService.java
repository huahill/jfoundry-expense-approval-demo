package io.huahill.jfoundry.demo.expenseapproval.application.claim.query;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.failure.ClaimAccessDeniedException;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.in.ExpenseClaimQueryUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.out.ExpenseClaimViewPort;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimDetail;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.ClaimSummary;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageQuery;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.view.ClaimViews.PageResult;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
import io.huahill.jfoundry.application.exception.NotFoundException;

@ApplicationService
public class ExpenseClaimQueryService implements ExpenseClaimQueryUseCase {

    private final ExpenseClaimViewPort viewPort;

    public ExpenseClaimQueryService(ExpenseClaimViewPort viewPort) {
        this.viewPort = viewPort;
    }

    @Override
    public PageResult<ClaimSummary> findMine(ApprovalActor actor, ClaimViews.ClaimState state, PageQuery page) {
        requireRole(actor, ApprovalRole.EMPLOYEE);
        validatePage(page);
        return viewPort.findOwned(UserId.of(actor.userId()), toDomainState(state), page);
    }

    @Override
    public PageResult<ClaimSummary> findManagerQueue(ApprovalActor actor, PageQuery page) {
        requireRole(actor, ApprovalRole.MANAGER);
        validatePage(page);
        return viewPort.findPendingManager(page);
    }

    @Override
    public PageResult<ClaimSummary> findFinanceQueue(ApprovalActor actor, PageQuery page) {
        requireRole(actor, ApprovalRole.FINANCE);
        validatePage(page);
        return viewPort.findPendingFinance(page);
    }

    @Override
    public ClaimDetail getDetail(ApprovalActor actor, ClaimId id) {
        ExpenseClaimId claimId = ExpenseClaimId.of(id.value());
        ClaimDetail detail = viewPort.findDetail(claimId)
                .orElseThrow(() -> new NotFoundException("Expense claim not found: " + id.value()));
        boolean authorized = switch (actor.role()) {
            case EMPLOYEE -> detail.claimantId().equals(actor.userId());
            case MANAGER -> detail.state() == ClaimViews.ClaimState.PENDING_MANAGER;
            case FINANCE -> detail.state() == ClaimViews.ClaimState.PENDING_FINANCE;
        };
        if (!authorized) {
            throw new ClaimAccessDeniedException("ApprovalActor cannot view this expense claim");
        }
        return detail;
    }

    /// No filter is a filter of its own: the contract state is absent, and so is the domain one.
    private static ClaimState toDomainState(ClaimViews.ClaimState state) {
        return state == null ? null : ClaimState.valueOf(state.name());
    }

    private static void validatePage(PageQuery page) {
        if (page == null || page.page() < 0 || page.size() < 1 || page.size() > 100) {
            throw new InvalidArgumentException("Page must be >= 0 and size must be between 1 and 100");
        }
    }

    private static void requireRole(ApprovalActor actor, ApprovalRole requiredRole) {
        if (actor.role() != requiredRole) {
            throw new InvalidArgumentException("This query requires role " + requiredRole);
        }
    }
}
