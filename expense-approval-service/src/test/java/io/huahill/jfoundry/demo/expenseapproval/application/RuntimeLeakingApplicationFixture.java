package io.huahill.jfoundry.demo.expenseapproval.application;

import org.springframework.stereotype.Component;

/// Counterexample for the runtime-neutrality rule: application core code that names a runtime type.
/// The architecture test imports it explicitly and expects the rule to reject it.
/// The dependency is a field and not an annotation, because Spring's component scan also sees
/// test classes and would turn an annotated fixture into a bean of every test context.
public class RuntimeLeakingApplicationFixture {

    private final Component collaborator = null;
}
