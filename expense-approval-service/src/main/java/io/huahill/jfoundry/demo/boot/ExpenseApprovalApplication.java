package io.huahill.jfoundry.demo.boot;

import io.huahill.jfoundry.demo.contracts.EventEnvelope;
import io.huahill.jfoundry.demo.contracts.ExpenseClaimApprovedV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaidV1;
import io.huahill.jfoundry.demo.contracts.ReimbursementPaymentFailedV1;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan(
        basePackages = "io.huahill.jfoundry.demo.expenseapproval.infrastructure",
        sqlSessionFactoryRef = "sqlSessionFactory")
@SpringBootApplication(scanBasePackages = {
        "io.huahill.jfoundry.demo.expenseapproval", "io.huahill.jfoundry.demo.boot"})
@RegisterReflectionForBinding({
        EventEnvelope.class,
        ExpenseClaimApprovedV1.class,
        ReimbursementPaidV1.class,
        ReimbursementPaymentFailedV1.class
})
public class ExpenseApprovalApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExpenseApprovalApplication.class, args);
    }
}
