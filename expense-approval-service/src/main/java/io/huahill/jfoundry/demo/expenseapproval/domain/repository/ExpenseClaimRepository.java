package io.huahill.jfoundry.demo.expenseapproval.domain.repository;

import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.domain.repository.AggregateRepository;

public interface ExpenseClaimRepository
        extends AggregateRepository<ExpenseClaim, ExpenseClaimId> {
}
