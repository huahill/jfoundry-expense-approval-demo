package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import java.math.BigDecimal;
import java.time.LocalDate;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ItemId;
import org.jmolecules.architecture.cqrs.Command;

@Command
public record UpdateExpenseItemCommand(
        ApprovalActor actor,
        ClaimId claimId,
        ItemId itemId,
        LocalDate expenseDate,
        ExpenseCategory category,
        BigDecimal amount,
        String description,
        String receiptReference) {
}
