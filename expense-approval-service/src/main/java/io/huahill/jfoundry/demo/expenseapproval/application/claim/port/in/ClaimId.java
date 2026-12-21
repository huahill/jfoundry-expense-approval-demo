package io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in;

/// The id of an expense claim as the inbound contracts of the claim name it. The handlers
/// translate it into the domain identifier, so a driving adapter never needs a domain type.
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
