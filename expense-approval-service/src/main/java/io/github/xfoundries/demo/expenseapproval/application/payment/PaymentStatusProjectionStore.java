package io.github.xfoundries.demo.expenseapproval.application.payment;

import java.time.Instant;
import java.util.Optional;

public interface PaymentStatusProjectionStore {

    void upsert(PaymentStatusProjection projection);

    /// The latest payment result projected for the claim, if the payment processor reported one.
    Optional<PaymentStatusProjection> find(String claimId);

    record PaymentStatusProjection(
            String claimId,
            String status,
            String paymentReference,
            String failureCode,
            String failureReason,
            Instant processedAt,
            String sourceEventId) {
    }
}
