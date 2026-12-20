package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import java.time.Duration;

/// Outcome of checking for the payment result of a claim.
public sealed interface ReimbursementWait permits ReimbursementWait.ResultAvailable, ReimbursementWait.Pending {

    /// The payment processor already reported a result; the reimbursement can be settled.
    record ResultAvailable(PaymentOutcome outcome) implements ReimbursementWait {
    }

    /// No result yet; the reimbursement waits for the given time before it needs an operator.
    record Pending(Duration timeout) implements ReimbursementWait {
    }
}
