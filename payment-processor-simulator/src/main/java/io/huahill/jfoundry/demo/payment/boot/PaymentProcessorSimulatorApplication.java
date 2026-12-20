package io.huahill.jfoundry.demo.payment.boot;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ExpenseClaimApprovedV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

@SpringBootApplication(scanBasePackages = "io.huahill.jfoundry.demo.payment")
@RegisterReflectionForBinding({
        EventEnvelope.class,
        ExpenseClaimApprovedV1.class,
        ReimbursementPaidV1.class,
        ReimbursementPaymentFailedV1.class
})
public class PaymentProcessorSimulatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PaymentProcessorSimulatorApplication.class, args);
    }
}
