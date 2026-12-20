package io.huahill.jfoundry.demo.expenseapproval.application.approval.port.out;

import java.time.Instant;

import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface ApprovedExpenseAmountPort {

    Money totalApproved(UserId employeeId, Instant fromInclusive, Instant toExclusive);
}
