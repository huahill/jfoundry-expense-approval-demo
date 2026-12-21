package io.huahill.jfoundry.demo.expenseapproval.application.approval;

import java.time.Clock;
import java.util.Objects;

import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalExecutor.Stage;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.application.exception.ExternalAccessException;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
import io.huahill.jfoundry.application.exception.NotFoundException;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionRunner;

/// Decides how far an approval carries a claim. An approval that needs a second approver only
/// moves the claim on; the approval that makes the claim approved is handed to the monthly-limit
/// guard, which runs it under the claimant's lock.
@ApplicationService
public class FinalApprovalCoordinator {

    private final ExpenseClaimRepository repository;
    private final TransactionRunner transactionRunner;
    private final Clock clock;
    private final MonthlyLimitGuard monthlyLimitGuard;

    public FinalApprovalCoordinator(
            ExpenseClaimRepository repository,
            TransactionRunner transactionRunner,
            Clock clock,
            MonthlyLimitGuard monthlyLimitGuard) {
        this.repository = Objects.requireNonNull(repository);
        this.transactionRunner = Objects.requireNonNull(transactionRunner);
        this.clock = Objects.requireNonNull(clock);
        this.monthlyLimitGuard = Objects.requireNonNull(monthlyLimitGuard);
    }

    public void approveByManager(ApproveExpenseClaimByManagerCommand command) {
        requireRole(command.actor(), ApprovalRole.MANAGER);
        UserId actorId = UserId.of(command.actor().userId());
        ExpenseClaimId claimId = ExpenseClaimId.of(command.claimId().value());
        ApprovalSnapshot snapshot = inTransaction(() -> {
            ExpenseClaim claim = load(claimId);
            claim.validateManagerApproval(actorId);
            return new ApprovalSnapshot(claim.claimant(), claim.financeApprovalRequired());
        });
        if (snapshot.financeApprovalRequired()) {
            inTransaction(() -> {
                ExpenseClaim claim = load(claimId);
                claim.approveByManager(actorId, clock.instant());
                repository.modify(claim);
                return null;
            });
            return;
        }
        monthlyLimitGuard.complete(claimId, actorId, snapshot.claimant(), Stage.MANAGER);
    }

    public void approveByFinance(ApproveExpenseClaimByFinanceCommand command) {
        requireRole(command.actor(), ApprovalRole.FINANCE);
        UserId actorId = UserId.of(command.actor().userId());
        ExpenseClaimId claimId = ExpenseClaimId.of(command.claimId().value());
        UserId claimant = inTransaction(() -> {
            ExpenseClaim claim = load(claimId);
            claim.validateFinanceApproval(actorId);
            return claim.claimant();
        });
        monthlyLimitGuard.complete(claimId, actorId, claimant, Stage.FINANCE);
    }

    private ExpenseClaim load(ExpenseClaimId id) {
        ExpenseClaim claim = repository.findById(id);
        if (claim == null) {
            throw new NotFoundException("Expense claim not found: " + id.value());
        }
        return claim;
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

    private static void requireRole(ApprovalActor actor, ApprovalRole role) {
        if (actor.role() != role) {
            throw new InvalidArgumentException("This action requires role " + role);
        }
    }

    private record ApprovalSnapshot(UserId claimant, boolean financeApprovalRequired) {
    }
}
