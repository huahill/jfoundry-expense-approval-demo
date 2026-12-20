package io.huahill.jfoundry.demo.boot;

import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.CreateExpenseClaimUseCase;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

/// Counterexample proving that the composition root is exempt from the unit boundary check only:
/// a type there that declares a role is still verified by the role rules, which reject a secondary
/// adapter that references a primary port.
@SecondaryAdapter
public class RoleBearingCompositionRootFixture {

    private final CreateExpenseClaimUseCase createExpenseClaim = null;
}
