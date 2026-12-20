package io.github.xfoundries.demo.expenseapproval.application.payment;

import io.huahill.jfoundry.application.ApplicationService;

import java.util.Objects;

import io.github.xfoundries.demo.contracts.EventEnvelope;
import io.github.xfoundries.demo.contracts.ReimbursementPaidV1;
import io.github.xfoundries.demo.contracts.ReimbursementPaymentFailedV1;
import io.github.xfoundries.demo.expenseapproval.application.payment.PaymentStatusProjectionStore.PaymentStatusProjection;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.PaymentOutcome;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.ReimbursementProcess;
import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.inbox.InboxExecutionResult;
import io.huahill.jfoundry.application.inbox.InboxTemplate;

@ApplicationService
public class PaymentResultProjector {

    public static final String CONSUMER_NAME = "expense-approval.payment-result-projector.v1";

    private final InboxTemplate inboxTemplate;
    private final PaymentStatusProjectionStore projectionStore;
    private final ReimbursementProcess reimbursementProcess;

    public PaymentResultProjector(
            InboxTemplate inboxTemplate,
            PaymentStatusProjectionStore projectionStore,
            ReimbursementProcess reimbursementProcess) {
        this.inboxTemplate = Objects.requireNonNull(inboxTemplate);
        this.projectionStore = Objects.requireNonNull(projectionStore);
        this.reimbursementProcess = Objects.requireNonNull(reimbursementProcess);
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
            projectionStore.upsert(projection);
            reimbursementProcess.signalPaymentResult(
                    ExpenseClaimId.of(projection.claimId()), PaymentOutcome.valueOf(projection.status()));
        }) == InboxExecutionResult.PROCESSED;
    }
}
