package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.ExpenseClaimQueryService;

/// Counterexample for the inbound contract: a type of a port package that reaches application
/// internals, which would hand whatever it reaches to every driving adapter. The architecture
/// test imports it explicitly and expects the unit structure rule to reject it.
public interface PortNamingInternalsFixture {

    ExpenseClaimQueryService queryService();
}
