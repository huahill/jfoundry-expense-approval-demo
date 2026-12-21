package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out;

import java.time.Instant;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;

/// One stored reimbursement record. The outcome and the settlement time are absent until the
/// settlement step ran.
public record ReimbursementEntry(String workflowId, PaymentOutcome outcome, Instant settledAt) {
}
