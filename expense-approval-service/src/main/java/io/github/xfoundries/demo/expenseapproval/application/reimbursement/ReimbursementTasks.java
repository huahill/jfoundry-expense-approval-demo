package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;

/// The two steps of the reimbursement workflow, called by the workflow engine while it drives a claim.
public interface ReimbursementTasks {

    /// Checks whether the payment result of the claim's reimbursement has arrived.
    ReimbursementWait awaitPaymentResult(ExpenseClaimId claimId);

    /// Completes the reimbursement after a payment result arrived.
    void settle(ExpenseClaimId claimId);
}
