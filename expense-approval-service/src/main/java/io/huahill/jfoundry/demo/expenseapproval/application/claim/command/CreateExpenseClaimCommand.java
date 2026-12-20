package io.huahill.jfoundry.demo.expenseapproval.application.claim.command;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalActor;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record CreateExpenseClaimCommand(ApprovalActor actor, String title) {
}
