package io.huahill.jfoundry.demo.expenseapproval.adapter.out.reimbursement;

import java.time.Instant;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementEntry;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;
import org.springframework.stereotype.Repository;

@SecondaryAdapter
@Repository
public class MybatisReimbursementRecordAdapter
        extends AbstractPersistenceAdapter
        implements ReimbursementRecordPort {

    private final ReimbursementMapper mapper;

    public MybatisReimbursementRecordAdapter(ReimbursementMapper mapper) {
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
