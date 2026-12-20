/// The expense approval Onion unit: the domain and application rings together with their
/// infrastructure. Only the application ring is exposed, so code outside the unit is expected to
/// enter through it.
@Onion(
        id = "expense-approval",
        description = "Expense claims from submission to final approval and the reimbursement that follows",
        exposes = Onion.Exposure.APPLICATION)
package io.huahill.jfoundry.demo.expenseapproval;

import org.jmolecules.architecture.onion.Onion;
