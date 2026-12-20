package io.github.xfoundries.demo.expenseapproval.infrastructure.reimbursement;

import java.time.Instant;
import java.util.Optional;

import io.github.xfoundries.demo.expenseapproval.application.reimbursement.PaymentOutcome;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.ReimbursementEntry;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.ReimbursementRecordStore;
import io.github.xfoundries.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;
import org.springframework.stereotype.Repository;

@Repository
public class MybatisReimbursementRecordStore
        extends AbstractPersistenceAdapter
        implements ReimbursementRecordStore {

    private final ReimbursementMapper mapper;

    public MybatisReimbursementRecordStore(ReimbursementMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void start(ExpenseClaimId claimId, String workflowId, Instant approvedAt) {
        add(() -> {
            if (mapper.selectById(claimId.value()) != null) {
                throw new IllegalStateException("Reimbursement already started for claim " + claimId.value());
            }
            ReimbursementData data = new ReimbursementData();
            data.setClaimId(claimId.value());
            data.setWorkflowId(workflowId);
            data.setCreatedAt(approvedAt);
            data.setUpdatedAt(approvedAt);
            if (mapper.insert(data) != 1) {
                throw new IllegalStateException("Reimbursement was not persisted for claim " + claimId.value());
            }
        });
    }

    @Override
    public Optional<ReimbursementEntry> find(ExpenseClaimId claimId) {
        return query(() -> Optional.ofNullable(mapper.selectById(claimId.value()))
                .map(data -> new ReimbursementEntry(
                        data.getWorkflowId(),
                        data.getOutcome() == null ? null : PaymentOutcome.valueOf(data.getOutcome()),
                        data.getSettledAt())));
    }

    @Override
    public void settle(ExpenseClaimId claimId, PaymentOutcome outcome, Instant settledAt) {
        modify(() -> {
            if (mapper.settle(claimId.value(), outcome.name(), settledAt) != 1) {
                throw new IllegalStateException("Reimbursement was not settled for claim " + claimId.value());
            }
        });
    }
}
