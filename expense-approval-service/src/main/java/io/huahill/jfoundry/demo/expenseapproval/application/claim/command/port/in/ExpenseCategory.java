package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

/// The kinds of expense an item can be filed under, as the inbound contract names them. The
/// command handlers map them onto the domain vocabulary by name.
public enum ExpenseCategory {
    TRAVEL,
    MEAL,
    LODGING,
    OFFICE_SUPPLIES,
    OTHER
}
