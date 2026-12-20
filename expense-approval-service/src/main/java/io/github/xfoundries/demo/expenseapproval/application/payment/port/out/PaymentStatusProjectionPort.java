package io.github.xfoundries.demo.expenseapproval.application.payment.port.out;

import java.time.Instant;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface PaymentStatusProjectionPort {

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
