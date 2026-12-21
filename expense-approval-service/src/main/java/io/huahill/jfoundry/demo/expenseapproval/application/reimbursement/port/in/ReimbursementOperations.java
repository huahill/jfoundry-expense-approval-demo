package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in;

import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.ReimbursementRecord;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/// What an operator or a query can do with the reimbursement of an approved claim.
@PrimaryPort
public interface ReimbursementOperations {

    /// Continues a failed reimbursement after an operator confirmed that the payment processor did
    /// not execute the payment. The payment wait starts over with a fresh timeout.
    void restartPaymentWait(ClaimId claimId);

    /// The reimbursement of the claim, or an empty value when the claim was never finally approved.
    Optional<ReimbursementRecord> find(ClaimId claimId);
}
