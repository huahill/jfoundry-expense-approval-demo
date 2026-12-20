package io.huahill.jfoundry.demo.boot;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.CreateExpenseClaimCommandHandler;

/// Counterexample for the unit boundary rule: code outside the unit that names an application
/// internal instead of an exposed primary port. The architecture test checks it with the default
/// boundary scope, which is what the composition root would face without its scope exclusion.
public class OutsideUnitReachingInternalsFixture {

    private final CreateExpenseClaimCommandHandler handler = null;
}
