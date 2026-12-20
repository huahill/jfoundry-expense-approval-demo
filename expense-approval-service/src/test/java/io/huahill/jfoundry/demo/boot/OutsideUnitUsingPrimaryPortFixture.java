package io.huahill.jfoundry.demo.boot;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimUseCase;

/// Code outside the unit that enters through an exposed primary port. The architecture test checks
/// it with the default boundary scope and expects the unit boundary rule to accept it.
public class OutsideUnitUsingPrimaryPortFixture {

    private final CreateExpenseClaimUseCase createExpenseClaim = null;
}
