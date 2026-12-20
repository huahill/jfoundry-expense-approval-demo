/// The expense approval hexagon: the application core together with all of its adapters.
/// Only the primary ports are exposed, so code outside the unit is expected to enter through them.
@Hexagon(
        id = "expense-approval",
        description = "Expense claims from submission to final approval and the reimbursement that follows",
        exposes = Hexagon.Exposure.PRIMARY_PORTS)
package io.huahill.jfoundry.demo.expenseapproval;

import org.jmolecules.architecture.hexagonal.Hexagon;
