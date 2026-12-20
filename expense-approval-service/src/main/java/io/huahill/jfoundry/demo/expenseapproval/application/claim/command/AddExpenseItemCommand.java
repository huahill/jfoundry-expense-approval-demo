package io.huahill.jfoundry.demo.expenseapproval.application.claim.command;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record AddExpenseItemCommand(
        ApprovalActor actor,
        ExpenseClaimId claimId,
        LocalDate expenseDate,
        ExpenseCategory category,
        BigDecimal amount,
        String description,
        String receiptReference) {
}
