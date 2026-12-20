package io.huahill.jfoundry.demo.expenseapproval.application.approval;

import java.util.List;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ExpenseClaimApprovedV1;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimApproved;
import io.huahill.jfoundry.application.event.externalization.DomainEventExternalizer;
import io.huahill.jfoundry.application.event.externalization.ExternalizedEvent;

public final class ExpenseClaimApprovedExternalizer implements DomainEventExternalizer<ExpenseClaimApproved> {

    private static final String TOPIC = "expense-approval.events.v1";
    private static final String PAYLOAD_TYPE = "expense-approval.claim-approved.v1";

    @Override
    public Class<ExpenseClaimApproved> sourceEventType() {
        return ExpenseClaimApproved.class;
    }

    @Override
    public List<ExternalizedEvent> externalize(ExpenseClaimApproved event) {
        String eventId = event.getEventId().toString();
        String claimId = event.claimId().value();
        EventEnvelope<ExpenseClaimApprovedV1> envelope = EventEnvelope.create(
                eventId,
                "ExpenseClaimApproved",
                1,
                event.approvedAt(),
                eventId,
                null,
                claimId,
                new ExpenseClaimApprovedV1(
                        claimId,
                        event.claimantId().value(),
                        event.amount().amount(),
                        "CNY",
                        event.approvedAt()));
        return List.of(new ExternalizedEvent(
                TOPIC,
                PAYLOAD_TYPE,
                envelope,
                claimId,
                "ExpenseClaim",
                claimId,
                null));
    }
}
