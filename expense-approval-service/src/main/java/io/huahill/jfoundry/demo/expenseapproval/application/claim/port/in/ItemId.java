package io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in;

/// The id of one expense item of a claim as the inbound contracts of the claim name it. The
/// handlers translate it into the domain identifier.
public record ItemId(String value) {

    public ItemId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Expense item id must not be blank");
        }
    }

    public static ItemId of(String value) {
        return new ItemId(value);
    }
}
