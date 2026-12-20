package io.huahill.jfoundry.demo.boot;

import org.jmolecules.architecture.onion.simplified.InfrastructureRing;

/// A type of the infrastructure ring for the counterexample next to it. The production
/// infrastructure types carry their ring only on the root package, and a role declared on a
/// package does not reach its sub-packages, so the counterexample needs a type that carries it.
@InfrastructureRing
public class InfrastructureRingTypeFixture {

    private final Object detail = null;
}
