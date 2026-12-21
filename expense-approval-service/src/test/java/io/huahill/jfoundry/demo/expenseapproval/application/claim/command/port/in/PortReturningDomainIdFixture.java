package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in;

import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;

public interface PortReturningDomainIdFixture {

    ExpenseClaimId create();
}
