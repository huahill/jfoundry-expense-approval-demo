package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import java.time.Instant;

/// One stored reimbursement record. The outcome and the settlement time are absent until the
/// settlement step ran.
public record ReimbursementEntry(String workflowId, PaymentOutcome outcome, Instant settledAt) {
}
