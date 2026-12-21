package io.huahill.jfoundry.demo.expenseapproval.adapter.in;

import io.huahill.jfoundry.demo.expenseapproval.application.payment.PaymentResultProjector;

/// Counterexample for the inbound access policy: a driving adapter that names an application
/// service instead of an inbound port. The architecture test imports it explicitly and expects
/// the unit structure rule to reject it.
public class DrivingAdapterNamingInternalsFixture {

    private final PaymentResultProjector projector = null;
}
