package io.huahill.jfoundry.demo.expenseapproval.adapter.out.reimbursement;

import java.time.Instant;
import java.util.Optional;

import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.PaymentOutcome;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementEntry;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;
import jakarta.persistence.EntityManager;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

@SecondaryAdapter
@Component
public class JpaReimbursementRecordAdapter
        extends AbstractPersistenceAdapter
        implements ReimbursementRecordPort {

    private final EntityManager entityManager;

    public JpaReimbursementRecordAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void start(ExpenseClaimId claimId, String workflowId, Instant approvedAt) {
        add(() -> {
            if (entityManager.find(ReimbursementEntity.class, claimId.value()) != null) {
                throw new IllegalStateException("Reimbursement already started for claim " + claimId.value());
            }
            entityManager.persist(new ReimbursementEntity(claimId.value(), workflowId, approvedAt));
        });
    }

    @Override
    public Optional<ReimbursementEntry> find(ExpenseClaimId claimId) {
        return query(() -> Optional.ofNullable(entityManager.find(ReimbursementEntity.class, claimId.value()))
                .map(entity -> new ReimbursementEntry(
                        entity.workflowId(),
                        entity.outcome() == null ? null : PaymentOutcome.valueOf(entity.outcome()),
                        entity.settledAt())));
    }

    @Override
    public void settle(ExpenseClaimId claimId, PaymentOutcome outcome, Instant settledAt) {
        modify(() -> {
            ReimbursementEntity entity = entityManager.find(ReimbursementEntity.class, claimId.value());
            if (entity == null || entity.settledAt() != null) {
                throw new IllegalStateException("Reimbursement was not settled for claim " + claimId.value());
            }
            entity.settle(outcome.name(), settledAt);
        });
    }
}
