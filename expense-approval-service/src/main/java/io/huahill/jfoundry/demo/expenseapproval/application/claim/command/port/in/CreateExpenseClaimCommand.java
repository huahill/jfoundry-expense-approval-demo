package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record CreateExpenseClaimCommand(ApprovalActor actor, String title) {
}
