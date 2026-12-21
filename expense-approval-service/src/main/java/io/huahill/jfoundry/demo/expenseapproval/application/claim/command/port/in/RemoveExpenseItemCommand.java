package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ItemId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record RemoveExpenseItemCommand(
        ApprovalActor actor, ClaimId claimId, ItemId itemId) {
}
