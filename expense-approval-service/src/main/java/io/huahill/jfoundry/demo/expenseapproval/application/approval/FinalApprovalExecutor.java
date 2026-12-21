package io.huahill.jfoundry.demo.expenseapproval.application.approval;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Objects;

import io.huahill.jfoundry.demo.expenseapproval.application.approval.port.out.ApprovedExpenseAmountPort;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.policy.MonthlyExpenseLimitPolicy;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.application.exception.NotFoundException;

/// Completes the final approval of a claim: reads the claim again, checks the claimant's monthly
/// limit, approves, saves, and starts the reimbursement. The caller runs it inside the claimant's
/// monthly-limit lock and in one transaction, so all of it commits together or not at all.
@ApplicationService
public class FinalApprovalExecutor {

    private final ExpenseClaimRepository repository;
    private final ApprovedExpenseAmountPort approvedExpenseAmountPort;
    private final ReimbursementProcessPort reimbursementPort;
    private final MonthlyExpenseLimitPolicy limitPolicy;
    private final ZoneId businessZone;

    public FinalApprovalExecutor(
            ExpenseClaimRepository repository,
            ApprovedExpenseAmountPort approvedExpenseAmountPort,
            ReimbursementProcessPort reimbursementPort,
            MonthlyExpenseLimitPolicy limitPolicy,
            ZoneId businessZone) {
        this.repository = Objects.requireNonNull(repository);
        this.approvedExpenseAmountPort = Objects.requireNonNull(approvedExpenseAmountPort);
        this.reimbursementPort = Objects.requireNonNull(reimbursementPort);
        this.limitPolicy = Objects.requireNonNull(limitPolicy);
        this.businessZone = Objects.requireNonNull(businessZone);
    }

    /// Completes the approval that {@code stage} names. The caller supplies the instant of the
    /// approval and the business month it belongs to, so the limit is checked for the same month
    /// the caller locked.
    public void complete(
            ExpenseClaimId claimId,
            UserId actorId,
            UserId expectedClaimant,
            Stage stage,
            Instant approvedAt,
            YearMonth businessMonth) {
        ExpenseClaim claim = load(claimId);
        if (!claim.claimant().equals(expectedClaimant)) {
            throw new IllegalStateException("Expense claim claimant changed unexpectedly");
        }
        if (stage == Stage.MANAGER) {
            claim.validateManagerApproval(actorId);
        } else {
            claim.validateFinanceApproval(actorId);
        }
        Instant from = businessMonth.atDay(1).atStartOfDay(businessZone).toInstant();
        Instant to = businessMonth.plusMonths(1).atDay(1).atStartOfDay(businessZone).toInstant();
        limitPolicy.ensureWithinLimit(
                approvedExpenseAmountPort.totalApproved(expectedClaimant, from, to), claim.total());
        if (stage == Stage.MANAGER) {
            claim.approveByManager(actorId, approvedAt);
        } else {
            claim.approveByFinance(actorId, approvedAt);
        }
        repository.modify(claim);
        // The claim is approved from here on. Its reimbursement is a cross-system process, so it is
        // handed to the workflow engine instead of becoming more claim state.
        reimbursementPort.start(claim.id(), approvedAt);
    }

    private ExpenseClaim load(ExpenseClaimId id) {
        ExpenseClaim claim = repository.findById(id);
        if (claim == null) {
            throw new NotFoundException("Expense claim not found: " + id.value());
        }
        return claim;
    }

    /// The approval whose signature makes the claim approved.
    public enum Stage {
        MANAGER,
        FINANCE
    }
}
