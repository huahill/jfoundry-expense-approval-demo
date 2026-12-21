package io.huahill.jfoundry.demo.expenseapproval.application.claim.view;

/// Claim identifier shared by use cases and reimbursement views in both port directions.
public record ClaimId(String value) {

    public ClaimId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Claim id must not be blank");
        }
    }

    public static ClaimId of(String value) {
        return new ClaimId(value);
    }
}
