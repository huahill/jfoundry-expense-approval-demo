package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
import io.huahill.jfoundry.application.idempotency.CommandFingerprint;
import io.huahill.jfoundry.application.idempotency.IdempotencyExecutor;
import io.huahill.jfoundry.application.idempotency.IdempotencyRequest;
import io.huahill.jfoundry.application.idempotency.IdempotencyResultCodec;
import java.time.Clock;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.view.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import org.jmolecules.architecture.cqrs.CommandHandler;

@ApplicationService
public class CreateExpenseClaimCommandHandler implements CreateExpenseClaimUseCase {

    private static final String IDEMPOTENCY_SCOPE = "expense-claim.create";

    private final ExpenseClaimRepository repository;
    private final Clock clock;
    private final IdempotencyExecutor idempotency;

    public CreateExpenseClaimCommandHandler(
            ExpenseClaimRepository repository, Clock clock, IdempotencyExecutor idempotency) {
        this.repository = repository;
        this.clock = clock;
        this.idempotency = idempotency;
    }

    @Override
    @CommandHandler
    public ClaimId create(CreateExpenseClaimCommand command) {
        IdempotencyRequest request = IdempotencyRequest.of(
                IDEMPOTENCY_SCOPE, command.idempotencyKey(),
                CommandFingerprint.sha256(command.actor(), command.title()));
        // The executor opens the transaction. The first run writes the claim and the idempotency
        // record together; a later request with the same key and input gets the stored claim id.
        String claimId = idempotency.executeLocal(request, IdempotencyResultCodec.string(),
                () -> createDraft(command).value());
        return ClaimId.of(claimId);
    }

    private ExpenseClaimId createDraft(CreateExpenseClaimCommand command) {
        if (command.actor().role() != ApprovalRole.EMPLOYEE) {
            throw new InvalidArgumentException("This action requires role EMPLOYEE");
        }
        ExpenseClaim claim = ExpenseClaim.draft(
                ExpenseClaimId.generate(), UserId.of(command.actor().userId()), command.title(), clock.instant());
        repository.add(claim);
        return claim.id();
    }
}
