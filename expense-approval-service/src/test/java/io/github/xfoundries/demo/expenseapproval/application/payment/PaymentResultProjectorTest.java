package io.github.xfoundries.demo.expenseapproval.application.payment;

import java.time.Instant;

import io.github.xfoundries.demo.contracts.EventEnvelope;
import io.github.xfoundries.demo.contracts.ReimbursementPaidV1;
import io.github.xfoundries.demo.contracts.ReimbursementPaymentFailedV1;
import io.github.xfoundries.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.github.xfoundries.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort.PaymentStatusProjection;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.PaymentOutcome;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.application.inbox.InboxClaim;
import io.huahill.jfoundry.application.inbox.InboxMessageStore;
import io.huahill.jfoundry.application.inbox.InboxTemplate;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionOptions;
import io.huahill.jfoundry.application.transaction.TransactionRunner;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentResultProjectorTest {

    private static final Instant NOW = Instant.parse("2026-07-13T08:00:00Z");

    private final InboxMessageStore inboxStore = mock(InboxMessageStore.class);
    private final PaymentStatusProjectionPort projectionPort = mock(PaymentStatusProjectionPort.class);
    private final ReimbursementProcessPort reimbursementPort = mock(ReimbursementProcessPort.class);
    private final TransactionRunner transactions = new TransactionRunner() {
        @Override
        public <T> T call(TransactionOptions options, TransactionCallback<T> callback) {
            return callback.execute();
        }
    };
    private final PaymentResultProjector projector = new PaymentResultProjector(
            new InboxTemplate(inboxStore, transactions), projectionPort, reimbursementPort);

    @Test
    void projectsPaidEventOnlyOnce() throws Exception {
        when(inboxStore.claim(any(), any(), any(), any()))
                .thenReturn(InboxClaim.fresh("claim-1"), InboxClaim.duplicate());
        when(inboxStore.markProcessed(any(), any(), any(), any())).thenReturn(true);
        EventEnvelope<ReimbursementPaidV1> event = EventEnvelope.create(
                "paid-event", "ReimbursementPaid", 1, NOW, "claim-1", "approval-event",
                "claim-1", new ReimbursementPaidV1("claim-1", "payment-1", NOW));

        assertThat(projector.projectPaid(event)).isTrue();
        assertThat(projector.projectPaid(event)).isFalse();

        ArgumentCaptor<PaymentStatusProjection> projection =
                ArgumentCaptor.forClass(PaymentStatusProjection.class);
        verify(projectionPort).upsert(projection.capture());
        assertThat(projection.getValue().status()).isEqualTo("PAID");
        assertThat(projection.getValue().paymentReference()).isEqualTo("payment-1");
        // A duplicate delivery is neither projected nor signalled again.
        verify(reimbursementPort).signalPaymentResult(ExpenseClaimId.of("claim-1"), PaymentOutcome.PAID);
    }

    @Test
    void mapsPaymentFailureDetails() throws Exception {
        when(inboxStore.claim(any(), any(), any(), any())).thenReturn(InboxClaim.fresh("claim-1"));
        when(inboxStore.markProcessed(any(), any(), any(), any())).thenReturn(true);
        EventEnvelope<ReimbursementPaymentFailedV1> event = EventEnvelope.create(
                "failed-event", "ReimbursementPaymentFailed", 1, NOW, "claim-1", "approval-event",
                "claim-1", new ReimbursementPaymentFailedV1(
                        "claim-1", "LIMIT", "Payment limit exceeded", NOW));

        assertThat(projector.projectFailed(event)).isTrue();

        ArgumentCaptor<PaymentStatusProjection> projection =
                ArgumentCaptor.forClass(PaymentStatusProjection.class);
        verify(projectionPort).upsert(projection.capture());
        assertThat(projection.getValue().status()).isEqualTo("FAILED");
        assertThat(projection.getValue().failureCode()).isEqualTo("LIMIT");
        verify(reimbursementPort).signalPaymentResult(ExpenseClaimId.of("claim-1"), PaymentOutcome.FAILED);
    }
}
