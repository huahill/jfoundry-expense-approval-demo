package io.huahill.jfoundry.demo.expenseapproval.application.unmarked;

/// Counterexample for the application role: application core code in a package that declares no
/// role, so the jMolecules role rules would not see it. The architecture test imports it
/// explicitly and expects the unit structure rule to reject it.
public class ApplicationPackageWithoutRoleFixture {

    private final Object collaborator = null;
}
