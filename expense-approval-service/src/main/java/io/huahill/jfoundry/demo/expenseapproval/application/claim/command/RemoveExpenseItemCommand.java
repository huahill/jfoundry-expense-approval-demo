package io.huahill.jfoundry.demo.expenseapproval.application.claim.command;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record RemoveExpenseItemCommand(
        ApprovalActor actor, ExpenseClaimId claimId, ExpenseItemId itemId) {
}
