package io.huahill.jfoundry.demo.payment.boot;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ExpenseClaimApprovedV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;

import static org.assertj.core.api.Assertions.assertThat;

class NativeBindingHintsTest {

    @Test
    void registersIntegrationContractsForNativeBinding() {
        RegisterReflectionForBinding binding = PaymentProcessorSimulatorApplication.class
                .getAnnotation(RegisterReflectionForBinding.class);

        assertThat(binding).isNotNull();
        assertThat(binding.value()).containsExactlyInAnyOrder(
                EventEnvelope.class,
                ExpenseClaimApprovedV1.class,
                ReimbursementPaidV1.class,
                ReimbursementPaymentFailedV1.class);
    }
}
