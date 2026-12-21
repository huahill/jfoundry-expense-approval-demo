package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record AddExpenseItemCommand(
        ApprovalActor actor,
        ClaimId claimId,
        LocalDate expenseDate,
        ExpenseCategory category,
        BigDecimal amount,
        String description,
        String receiptReference) {
}
