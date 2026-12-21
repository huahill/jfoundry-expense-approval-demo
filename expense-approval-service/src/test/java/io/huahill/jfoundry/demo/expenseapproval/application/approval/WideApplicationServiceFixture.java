package io.huahill.jfoundry.demo.expenseapproval.application.approval;

/// Counterexample for the width of an application service: a service that takes more
/// collaborators than the unit structure rule allows, which usually means it has taken over a
/// whole flow. The architecture test imports it explicitly and expects the rule to reject it.
public class WideApplicationServiceFixture {

    public WideApplicationServiceFixture(
            Object first, Object second, Object third, Object fourth,
            Object fifth, Object sixth, Object seventh, Object eighth) {
    }
}
