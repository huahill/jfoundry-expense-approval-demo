package io.huahill.jfoundry.demo.expenseapproval.application.claim.command;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record UpdateExpenseItemCommand(
        ApprovalActor actor,
        ExpenseClaimId claimId,
        ExpenseItemId itemId,
        LocalDate expenseDate,
        ExpenseCategory category,
        BigDecimal amount,
        String description,
        String receiptReference) {
}
