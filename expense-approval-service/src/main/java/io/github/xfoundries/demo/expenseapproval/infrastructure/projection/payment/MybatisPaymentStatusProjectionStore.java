package io.github.xfoundries.demo.expenseapproval.infrastructure.projection.payment;

import io.github.xfoundries.demo.expenseapproval.application.payment.PaymentStatusProjectionStore;
import io.github.xfoundries.demo.expenseapproval.application.payment.PaymentStatusProjectionStore.PaymentStatusProjection;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;

import java.util.Optional;

import org.springframework.stereotype.Repository;

@Repository
public class MybatisPaymentStatusProjectionStore
        extends AbstractPersistenceAdapter
        implements PaymentStatusProjectionStore {

    private final PaymentStatusMapper mapper;

    public MybatisPaymentStatusProjectionStore(PaymentStatusMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void upsert(PaymentStatusProjection projection) {
        modify(() -> {
            PaymentStatusData data = new PaymentStatusData();
            data.setClaimId(projection.claimId());
            data.setStatus(projection.status());
            data.setPaymentReference(projection.paymentReference());
            data.setFailureCode(projection.failureCode());
            data.setFailureReason(projection.failureReason());
            data.setProcessedAt(projection.processedAt());
            data.setSourceEventId(projection.sourceEventId());
            data.setUpdatedAt(projection.processedAt());
            if (!mapper.insertOrUpdate(data)) {
                throw new IllegalStateException("Payment status projection was not persisted");
            }
        });
    }

    @Override
    public Optional<PaymentStatusProjection> find(String claimId) {
        return query(() -> Optional.ofNullable(mapper.selectById(claimId))
                .map(MybatisPaymentStatusProjectionStore::toProjection));
    }

    private static PaymentStatusProjection toProjection(PaymentStatusData data) {
        return new PaymentStatusProjection(
                data.getClaimId(),
                data.getStatus(),
                data.getPaymentReference(),
                data.getFailureCode(),
                data.getFailureReason(),
                data.getProcessedAt(),
                data.getSourceEventId());
    }
}
