package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out;

import java.time.Instant;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.ReimbursementRecord;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/// Control of the reimbursement process behind an approved claim. One process exists per claim.
@SecondaryPort
public interface ReimbursementProcessPort {

    /// Starts the reimbursement of a claim that just became approved. Joins the caller's transaction,
    /// so the approval and the reimbursement start together or not at all.
    void start(ExpenseClaimId claimId, Instant approvedAt);

    /// Hands a reported payment result to the running reimbursement.
    void signalPaymentResult(ExpenseClaimId claimId, PaymentOutcome outcome);

    /// Continues a failed reimbursement after an operator confirmed that the payment processor did
    /// not execute the payment. The payment wait starts over with a fresh timeout.
    void restartPaymentWait(ExpenseClaimId claimId);

    /// The reimbursement of the claim, or an empty value when the claim never entered the process.
    Optional<ReimbursementRecord> find(ExpenseClaimId claimId);
}
