package io.huahill.jfoundry.demo.boot;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.ExpenseClaimQueryService;

/// Code outside the unit that enters through the exposed application ring. The architecture test
/// checks it with the default boundary scope and expects the unit boundary rule to accept it.
public class OutsideUnitUsingApplicationRingFixture {

    private final ExpenseClaimQueryService queries = null;
}
