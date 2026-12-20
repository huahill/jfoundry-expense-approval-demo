package io.huahill.jfoundry.demo.expenseapproval.domain;

import org.springframework.stereotype.Component;

/// Counterexample for the runtime-neutrality rule: domain code that names a runtime type.
/// The architecture test imports it explicitly and expects the rule to reject it.
public class RuntimeLeakingDomainFixture {

    private final Component collaborator = null;
}
