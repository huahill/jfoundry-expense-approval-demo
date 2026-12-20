package io.huahill.jfoundry.demo.expenseapproval;

import io.huahill.jfoundry.demo.boot.ExpenseApprovalApplication;

/// Counterexample for the unit-to-composition-root rule: unit code that names the composition root.
/// The architecture test imports it explicitly and expects the rule to reject it.
public class UnitReachingCompositionRootFixture {

    private final ExpenseApprovalApplication application = null;
}
