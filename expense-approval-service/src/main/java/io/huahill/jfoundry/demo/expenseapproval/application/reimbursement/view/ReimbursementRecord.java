package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view;

import java.time.Instant;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;

/// The reimbursement of one approved claim and where its workflow stands.
public record ReimbursementRecord(
        ClaimId claimId,
        String workflowId,
        String workflowStatus,
        PaymentOutcome outcome,
        Instant settledAt) {
}
