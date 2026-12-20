package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import java.time.Instant;

import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;

/// The reimbursement of one approved claim and where its workflow stands.
public record ReimbursementRecord(
        ExpenseClaimId claimId,
        String workflowId,
        String workflowStatus,
        PaymentOutcome outcome,
        Instant settledAt) {
}
