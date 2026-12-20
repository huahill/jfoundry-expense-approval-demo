package io.huahill.jfoundry.demo.contracts;

import java.time.Instant;

public record ReimbursementPaymentFailedV1(
        String claimId,
        String failureCode,
        String failureReason,
        Instant failedAt) {
}
