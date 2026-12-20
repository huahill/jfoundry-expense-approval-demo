package io.huahill.jfoundry.demo.expenseapproval.application.approval;

import java.time.Instant;

import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;

public interface ApprovedExpenseAmountReader {

    Money totalApproved(UserId employeeId, Instant fromInclusive, Instant toExclusive);
}
