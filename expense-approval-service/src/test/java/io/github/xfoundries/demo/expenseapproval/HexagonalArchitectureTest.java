package io.github.xfoundries.demo.expenseapproval;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import com.tngtech.archunit.lang.ArchRule;
import io.github.xfoundries.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.github.xfoundries.demo.expenseapproval.application.approval.port.out.ApprovedExpenseAmountPort;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.github.xfoundries.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.test.archunit.HexagonalAdapterPackageConvention;
import io.huahill.jfoundry.test.archunit.JFoundryRules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

@AnalyzeClasses(packages = "io.github.xfoundries.demo.expenseapproval")
class HexagonalArchitectureTest {

    @ArchTest
    static final ArchTests jfoundryRules = JFoundryRules.hexagonalStrict();

    @ArchTest
    static final ArchRule adapterPackages = JFoundryRules.hexagonalAdapterPackageConvention(
            HexagonalAdapterPackageConvention.IN_OUT);

    @ArchTest
    static final ArchRule paymentStatusProjectionAdapterPackage = classes()
            .that().implement(PaymentStatusProjectionPort.class)
            .should().resideInAPackage("..adapter.out.projection..");

    @ArchTest
    static final ArchRule approvedExpenseAmountLookupAdapterPackage = classes()
            .that().implement(ApprovedExpenseAmountPort.class)
            .should().resideInAPackage("..adapter.out.lookup..");

    @ArchTest
    static final ArchRule reimbursementProcessAdapterPackage = classes()
            .that().implement(ReimbursementProcessPort.class)
            .should().resideInAPackage("..adapter.out.workflow..");

    @ArchTest
    static final ArchRule reimbursementRecordAdapterPackage = classes()
            .that().implement(ReimbursementRecordPort.class)
            .should().resideInAPackage("..adapter.out.reimbursement..");

    @ArchTest
    static final ArchRule reimbursementTaskHandlersPackage = classes()
            .that().haveSimpleName("ReimbursementTaskHandlers")
            .should().resideInAPackage("..adapter.in.workflow..");

    @ArchTest
    static final ArchTests jmoleculesDddRules = JFoundryRules.jmoleculesDdd();

    @ArchTest
    static final ArchTests aggregateRepositoryRules = JFoundryRules.aggregateRepositoryConventions();

    @ArchTest
    static final ArchTests cqrsRules = JFoundryRules.cqrs();
}
