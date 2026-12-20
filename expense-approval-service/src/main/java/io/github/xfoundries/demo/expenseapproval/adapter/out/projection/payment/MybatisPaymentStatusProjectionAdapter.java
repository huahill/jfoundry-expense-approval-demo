package io.github.xfoundries.demo.expenseapproval.adapter.out.projection.payment;

import io.github.xfoundries.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.github.xfoundries.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort.PaymentStatusProjection;
import java.util.Optional;

import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import io.huahill.jfoundry.infrastructure.persistence.AbstractPersistenceAdapter;
import org.springframework.stereotype.Repository;

@SecondaryAdapter
@Repository
public class MybatisPaymentStatusProjectionAdapter
        extends AbstractPersistenceAdapter
        implements PaymentStatusProjectionPort {

    private final PaymentStatusMapper mapper;

    public MybatisPaymentStatusProjectionAdapter(PaymentStatusMapper mapper) {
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
                .map(MybatisPaymentStatusProjectionAdapter::toProjection));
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
