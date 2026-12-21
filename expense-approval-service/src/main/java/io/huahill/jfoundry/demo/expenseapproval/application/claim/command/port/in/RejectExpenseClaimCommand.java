package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record RejectExpenseClaimCommand(ApprovalActor actor, ClaimId claimId, String reason) {
}
