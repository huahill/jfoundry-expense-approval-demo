package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import java.time.Clock;
import java.time.Instant;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
import io.huahill.jfoundry.application.exception.NotFoundException;
import io.huahill.jfoundry.application.exception.ExternalAccessException;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionRunner;

public final class ExpenseClaimCommandSupport {

    private final ExpenseClaimRepository repository;
    private final Clock clock;
    private final TransactionRunner transactions;

    public ExpenseClaimCommandSupport(
            ExpenseClaimRepository repository, Clock clock, TransactionRunner transactions) {
        this.repository = repository;
        this.clock = clock;
        this.transactions = transactions;
    }

    ExpenseClaim load(ClaimId id) {
        ExpenseClaim claim = repository.findById(ExpenseClaimId.of(id.value()));
        if (claim == null) {
            throw new NotFoundException("Expense claim not found: " + id.value());
        }
        return claim;
    }

    /// The domain user id of the actor a command names.
    static UserId actorId(ApprovalActor actor) {
        return UserId.of(actor.userId());
    }

    void requireRole(ApprovalActor actor, ApprovalRole requiredRole) {
        if (actor.role() != requiredRole) {
            throw new InvalidArgumentException("This action requires role " + requiredRole);
        }
    }

    Instant now() {
        return clock.instant();
    }

    void save(ExpenseClaim claim) {
        repository.modify(claim);
    }

    <T> T inTransaction(TransactionCallback<T> callback) {
        try {
            return transactions.call(callback);
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ExternalAccessException("Expense claim transaction failed", exception);
        }
    }
}
