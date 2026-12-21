package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/// The two steps of the reimbursement workflow, called by the workflow engine while it drives a claim.
@PrimaryPort
public interface ReimbursementTasks {

    /// Checks whether the payment result of the claim's reimbursement has arrived.
    ReimbursementWait awaitPaymentResult(ClaimId claimId);

    /// Completes the reimbursement after a payment result arrived.
    void settle(ClaimId claimId);
}
