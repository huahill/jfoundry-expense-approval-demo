package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out;

import java.time.Instant;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementEntry;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

/// The business record of a claim's reimbursement: the link between the claim and its workflow, and
/// the settlement written by the settlement step.
@SecondaryPort
public interface ReimbursementRecordPort {

    /// Creates the record that links a finally approved claim to its reimbursement workflow.
    void start(ExpenseClaimId claimId, String workflowId, Instant approvedAt);

    /// The record of the claim, or an empty value when the claim never entered the reimbursement process.
    Optional<ReimbursementEntry> find(ExpenseClaimId claimId);

    /// Records that the reimbursement was settled with the given payment outcome.
    void settle(ExpenseClaimId claimId, PaymentOutcome outcome, Instant settledAt);
}
