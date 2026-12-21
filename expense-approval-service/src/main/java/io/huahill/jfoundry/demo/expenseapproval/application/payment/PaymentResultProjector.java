package io.huahill.jfoundry.demo.expenseapproval.application.payment;

import io.huahill.jfoundry.application.ApplicationService;

import java.util.Objects;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort.PaymentStatusProjection;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.in.PaymentResultUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.inbox.InboxExecutionResult;
import io.huahill.jfoundry.application.inbox.InboxTemplate;

@ApplicationService
public class PaymentResultProjector implements PaymentResultUseCase {

    private final InboxTemplate inboxTemplate;
    private final PaymentStatusProjectionPort projectionPort;
    private final ReimbursementProcessPort reimbursementPort;

    public PaymentResultProjector(
            InboxTemplate inboxTemplate,
            PaymentStatusProjectionPort projectionPort,
            ReimbursementProcessPort reimbursementPort) {
        this.inboxTemplate = Objects.requireNonNull(inboxTemplate);
        this.projectionPort = Objects.requireNonNull(projectionPort);
        this.reimbursementPort = Objects.requireNonNull(reimbursementPort);
    }

    public boolean projectPaid(EventEnvelope<ReimbursementPaidV1> event) throws Exception {
        ReimbursementPaidV1 payload = event.payload();
        return project(event.eventId(), new PaymentStatusProjection(
                payload.claimId(), "PAID", payload.paymentReference(), null, null,
                payload.paidAt(), event.eventId()));
    }

    public boolean projectFailed(EventEnvelope<ReimbursementPaymentFailedV1> event) throws Exception {
        ReimbursementPaymentFailedV1 payload = event.payload();
        return project(event.eventId(), new PaymentStatusProjection(
                payload.claimId(), "FAILED", null, payload.failureCode(), payload.failureReason(),
                payload.failedAt(), event.eventId()));
    }

    private boolean project(String eventId, PaymentStatusProjection projection) throws Exception {
        return inboxTemplate.executeOnce(eventId, CONSUMER_NAME, () -> {
            // The projection and the signal that continues the reimbursement commit together.
            projectionPort.upsert(projection);
            reimbursementPort.signalPaymentResult(
                    ExpenseClaimId.of(projection.claimId()), PaymentOutcome.valueOf(projection.status()));
        }) == InboxExecutionResult.PROCESSED;
    }
}
