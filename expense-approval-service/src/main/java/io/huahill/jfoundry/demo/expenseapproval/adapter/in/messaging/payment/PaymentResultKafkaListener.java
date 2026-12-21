package io.huahill.jfoundry.demo.expenseapproval.adapter.in.messaging.payment;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.in.PaymentResultUseCase;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@PrimaryAdapter
@Component
public class PaymentResultKafkaListener {

    private final ObjectMapper objectMapper;
    private final PaymentResultUseCase paymentResults;

    public PaymentResultKafkaListener(ObjectMapper objectMapper, PaymentResultUseCase paymentResults) {
        this.objectMapper = objectMapper;
        this.paymentResults = paymentResults;
    }

    @KafkaListener(
            topics = "${expense-approval.messaging.payment-results-topic:payment.events.v1}",
            groupId = PaymentResultUseCase.CONSUMER_NAME,
            autoStartup = "${expense-approval.messaging.kafka-listener-enabled:false}")
    public void onMessage(String json) throws Exception {
        JsonNode envelope = objectMapper.readTree(json);
        String eventType = envelope.path("eventType").asString();
        if ("ReimbursementPaid".equals(eventType)) {
            paymentResults.projectPaid(objectMapper.readValue(
                    json, new TypeReference<EventEnvelope<ReimbursementPaidV1>>() {
                    }));
            return;
        }
        if ("ReimbursementPaymentFailed".equals(eventType)) {
            paymentResults.projectFailed(objectMapper.readValue(
                    json, new TypeReference<EventEnvelope<ReimbursementPaymentFailedV1>>() {
                    }));
            return;
        }
        throw new IllegalArgumentException("Unsupported payment event type: " + eventType);
    }
}
