package io.huahill.jfoundry.demo.expenseapproval.application.approval;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Objects;

import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.application.exception.ExternalAccessException;
import io.huahill.jfoundry.application.lock.LockExecutor;
import io.huahill.jfoundry.application.lock.LockKey;
import io.huahill.jfoundry.application.lock.LockOptions;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionRunner;

/// Keeps the final approvals of one claimant mutually exclusive per business month: the monthly
/// limit only holds if two claims of the same claimant cannot pass its check at the same time.
/// The approval runs in a transaction that starts once the lock is held, so it reads what the
/// approval before it committed.
@ApplicationService
public class MonthlyLimitGuard {

    private final LockExecutor lockExecutor;
    private final TransactionRunner transactionRunner;
    private final Clock clock;
    private final ZoneId businessZone;
    private final LockOptions lockOptions;
    private final FinalApprovalExecutor finalApproval;

    public MonthlyLimitGuard(
            LockExecutor lockExecutor,
            TransactionRunner transactionRunner,
            Clock clock,
            ZoneId businessZone,
            Duration lockWaitTime,
            FinalApprovalExecutor finalApproval) {
        this.lockExecutor = Objects.requireNonNull(lockExecutor);
        this.transactionRunner = Objects.requireNonNull(transactionRunner);
        this.clock = Objects.requireNonNull(clock);
        this.businessZone = Objects.requireNonNull(businessZone);
        this.lockOptions = LockOptions.builder()
                .waitTime(Objects.requireNonNull(lockWaitTime))
                .build();
        this.finalApproval = Objects.requireNonNull(finalApproval);
    }

    /// Completes the final approval of the claim while holding the claimant's lock for the
    /// business month of the approval.
    public void complete(
            ExpenseClaimId claimId, UserId actorId, UserId claimant, FinalApprovalExecutor.Stage stage) {
        Instant approvedAt = clock.instant();
        YearMonth month = YearMonth.from(approvedAt.atZone(businessZone));
        String lockName = "expense-approval:monthly-limit:%s:%s"
                .formatted(claimant.value(), month);
        try {
            lockExecutor.execute(new LockKey("expense-approval.monthly-limit", lockName), lockOptions, () -> {
                inTransaction(() -> {
                    finalApproval.complete(claimId, actorId, claimant, stage, approvedAt, month);
                    return null;
                });
                return null;
            });
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new ExternalAccessException("Unable to coordinate final expense approval", failure);
        }
    }

    private <T> T inTransaction(TransactionCallback<T> callback) {
        try {
            return transactionRunner.call(callback);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new ExternalAccessException("Expense approval transaction failed", failure);
        }
    }
}
