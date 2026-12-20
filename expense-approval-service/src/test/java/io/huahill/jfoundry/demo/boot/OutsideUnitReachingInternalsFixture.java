package io.huahill.jfoundry.demo.boot;

import io.huahill.jfoundry.demo.expenseapproval.infrastructure.persistence.claim.MybatisExpenseClaimRepository;

/// Counterexample for the unit boundary rule: code outside the unit that names an infrastructure
/// type instead of entering through the exposed application ring. The architecture test checks it
/// with the default boundary scope, which is what the composition root would face without its
/// scope exclusion.
public class OutsideUnitReachingInternalsFixture {

    private final MybatisExpenseClaimRepository repository = null;
}
