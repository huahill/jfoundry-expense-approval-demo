package io.huahill.jfoundry.demo.expenseapproval.infrastructure.lookup.claim;

import java.time.Instant;

import io.huahill.jfoundry.demo.expenseapproval.application.approval.ApprovedExpenseAmountReader;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.infrastructure.persistence.claim.ExpenseClaimMapper;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;
import org.springframework.stereotype.Repository;

@Repository
public class MybatisApprovedExpenseAmountReader
        extends AbstractPersistenceAdapter
        implements ApprovedExpenseAmountReader {

    private final ExpenseClaimMapper mapper;

    public MybatisApprovedExpenseAmountReader(ExpenseClaimMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Money totalApproved(
            UserId employeeId, Instant fromInclusive, Instant toExclusive) {
        return query(() -> new Money(mapper.sumApprovedAmount(
                employeeId.value(), fromInclusive, toExclusive)));
    }
}
