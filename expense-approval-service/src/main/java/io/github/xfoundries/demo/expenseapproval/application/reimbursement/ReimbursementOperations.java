package io.github.xfoundries.demo.expenseapproval.application.reimbursement;

import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;

import java.util.Optional;

/// What an operator or a query can do with the reimbursement of an approved claim.
public interface ReimbursementOperations {

    /// Continues a failed reimbursement after an operator confirmed that the payment processor did
    /// not execute the payment. The payment wait starts over with a fresh timeout.
    void restartPaymentWait(ExpenseClaimId claimId);

    /// The reimbursement of the claim, or an empty value when the claim was never finally approved.
    Optional<ReimbursementRecord> find(ExpenseClaimId claimId);
}
