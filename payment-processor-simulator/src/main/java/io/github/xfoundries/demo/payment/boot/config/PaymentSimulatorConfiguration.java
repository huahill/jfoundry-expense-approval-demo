package io.github.xfoundries.demo.payment.boot.config;

import java.time.Clock;
import java.util.UUID;

import io.github.xfoundries.demo.payment.application.ExpenseClaimApprovedProcessor;
import io.github.xfoundries.demo.payment.application.PaymentRule;
import io.huahill.jfoundry.application.inbox.InboxTemplate;
import io.huahill.jfoundry.application.outbox.OutboxTemplate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(PaymentLimitProperties.class)
public class PaymentSimulatorConfiguration {

    @Bean
    PaymentRule paymentRule(PaymentLimitProperties properties) {
        return new PaymentRule(properties.amount(), properties.currency());
    }

    @Bean
    Clock paymentClock() {
        return Clock.systemUTC();
    }

    @Bean
    ExpenseClaimApprovedProcessor expenseClaimApprovedProcessor(
            InboxTemplate inboxTemplate,
            OutboxTemplate outboxTemplate,
            PaymentRule paymentRule,
            Clock paymentClock) {
        return new ExpenseClaimApprovedProcessor(
                inboxTemplate,
                outboxTemplate,
                paymentRule,
                paymentClock,
                () -> UUID.randomUUID().toString());
    }
}
