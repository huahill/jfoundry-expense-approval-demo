package io.huahill.jfoundry.demo.expenseapproval.application.reimbursement;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort.PaymentStatusProjection;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementWait.Pending;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementWait.ResultAvailable;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementTasks;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.in.ReimbursementWait;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.application.ApplicationService;

/// The business meaning of the two reimbursement steps. The workflow engine decides when a step
/// runs; this service decides what it does. It does not talk to the engine itself, so the engine
/// can be built with handlers that call it.
@ApplicationService
public class ReimbursementTaskService implements ReimbursementTasks {

    private final PaymentStatusProjectionPort paymentStatusPort;
    private final ReimbursementRecordPort recordPort;
    private final Duration paymentResultTimeout;
    private final Clock clock;

    public ReimbursementTaskService(
            PaymentStatusProjectionPort paymentStatusPort,
            ReimbursementRecordPort recordPort,
            Duration paymentResultTimeout,
            Clock clock) {
        this.paymentStatusPort = Objects.requireNonNull(paymentStatusPort);
        this.recordPort = Objects.requireNonNull(recordPort);
        this.paymentResultTimeout = Objects.requireNonNull(paymentResultTimeout);
        this.clock = Objects.requireNonNull(clock);
    }

    /// A result that arrived before this step ran completes the wait immediately. That covers a
    /// payment result the workflow was not waiting for yet.
    @Override
    public ReimbursementWait awaitPaymentResult(ClaimId claimId) {
        return paymentResult(claimId)
                .map(projection -> (ReimbursementWait) new ResultAvailable(
                        PaymentOutcome.valueOf(projection.status())))
                .orElseGet(() -> new Pending(paymentResultTimeout));
    }

    /// The payment projection is the record of the result, so the settlement reads it from there
    /// instead of relying on the workflow to carry it between the two steps.
    @Override
    public void settle(ClaimId claimId) {
        PaymentStatusProjection result = paymentResult(claimId).orElseThrow(() ->
                new IllegalStateException("Reimbursement of claim " + claimId.value()
                        + " cannot be settled without a payment result"));
        recordPort.settle(ExpenseClaimId.of(claimId.value()), PaymentOutcome.valueOf(result.status()), clock.instant());
    }

    private Optional<PaymentStatusProjection> paymentResult(ClaimId claimId) {
        return paymentStatusPort.find(claimId.value());
    }
}
