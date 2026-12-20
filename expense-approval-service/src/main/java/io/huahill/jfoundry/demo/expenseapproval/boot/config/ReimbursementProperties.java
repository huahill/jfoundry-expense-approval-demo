package io.huahill.jfoundry.demo.expenseapproval.boot.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("expense-approval.reimbursement")
public record ReimbursementProperties(Duration paymentResultTimeout) {
}
