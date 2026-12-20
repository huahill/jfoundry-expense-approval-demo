package io.huahill.jfoundry.demo.boot;

import org.jmolecules.architecture.onion.simplified.ApplicationRing;

/// Counterexample proving that the composition root is exempt from the unit boundary check only:
/// a type there that declares a role is still verified by the role rules, which reject an
/// application ring type that references an infrastructure ring type.
@ApplicationRing
public class ApplicationRingInCompositionRootFixture {

    private final InfrastructureRingTypeFixture infrastructure = null;
}
