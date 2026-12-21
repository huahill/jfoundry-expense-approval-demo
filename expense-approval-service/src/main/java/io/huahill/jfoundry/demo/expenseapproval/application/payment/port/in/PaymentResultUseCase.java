package io.huahill.jfoundry.demo.expenseapproval.application.payment.port.in;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

/// Records the payment result that the payment processor reported for the reimbursement of an
/// approved claim, and hands the result to the running reimbursement.
@PrimaryPort
public interface PaymentResultUseCase {

    /// The name under which the results are consumed: it deduplicates the events this contract
    /// processes, and the listener uses it as its consumer group.
    String CONSUMER_NAME = "expense-approval.payment-result-projector.v1";

    /// Records a payment that was paid. Returns whether this call processed the event; an event
    /// that was processed before is skipped.
    boolean projectPaid(EventEnvelope<ReimbursementPaidV1> event) throws Exception;

    /// Records a payment that failed. Returns whether this call processed the event.
    boolean projectFailed(EventEnvelope<ReimbursementPaymentFailedV1> event) throws Exception;
}
