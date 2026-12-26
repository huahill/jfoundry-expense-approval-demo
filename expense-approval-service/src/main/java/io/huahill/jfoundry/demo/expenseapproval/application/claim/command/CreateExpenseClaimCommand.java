package io.huahill.jfoundry.demo.expenseapproval.application.claim.command;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalActor;
import org.jmolecules.architecture.cqrs.Command;

/// `idempotencyKey` identifies one creation intent, so a retry of the same request reuses it.
@Command
public record CreateExpenseClaimCommand(ApprovalActor actor, String title, String idempotencyKey) {
}
