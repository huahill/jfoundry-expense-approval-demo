package io.huahill.jfoundry.demo.boot.config;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalCoordinator;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalExecutor;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.MonthlyLimitGuard;
import io.huahill.jfoundry.demo.expenseapproval.domain.policy.MonthlyExpenseLimitPolicy;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.AddExpenseItemCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.ApproveExpenseClaimByFinanceCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.ApproveExpenseClaimByManagerCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.ExpenseClaimCommandSupport;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.CreateExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.RejectExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.RemoveExpenseItemCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.ReopenExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.SubmitExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.UpdateExpenseItemCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler.WithdrawExpenseClaimCommandHandler;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.in.ExpenseClaimQueryUseCase;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.port.out.ExpenseClaimViewPort;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.port.out.ApprovedExpenseAmountPort;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.ExpenseClaimApprovedExternalizer;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.PaymentResultProjector;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.ExpenseClaimQueryService;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementOperationsService;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementTaskService;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.lock.LockExecutor;
import io.huahill.jfoundry.application.idempotency.IdempotencyExecutor;
import io.huahill.jfoundry.application.inbox.InboxTemplate;
import io.huahill.jfoundry.application.transaction.TransactionRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(ReimbursementProperties.class)
public class ApplicationConfiguration {

    /// The business month of an approval is the month of this zone, not of the server clock.
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    @Bean
    Clock applicationClock() {
        return Clock.systemUTC();
    }

    @Bean
    ExpenseClaimCommandSupport expenseClaimCommandSupport(
            ExpenseClaimRepository repository, Clock applicationClock, TransactionRunner transactionRunner) {
        return new ExpenseClaimCommandSupport(repository, applicationClock, transactionRunner);
    }

    @Bean
    CreateExpenseClaimCommandHandler createExpenseClaimCommandHandler(
            ExpenseClaimRepository repository, Clock applicationClock, IdempotencyExecutor idempotencyExecutor) {
        return new CreateExpenseClaimCommandHandler(repository, applicationClock, idempotencyExecutor);
    }

    @Bean
    AddExpenseItemCommandHandler addExpenseItemCommandHandler(ExpenseClaimCommandSupport support) {
        return new AddExpenseItemCommandHandler(support);
    }

    @Bean
    UpdateExpenseItemCommandHandler updateExpenseItemCommandHandler(ExpenseClaimCommandSupport support) {
        return new UpdateExpenseItemCommandHandler(support);
    }

    @Bean
    RemoveExpenseItemCommandHandler removeExpenseItemCommandHandler(ExpenseClaimCommandSupport support) {
        return new RemoveExpenseItemCommandHandler(support);
    }

    @Bean
    SubmitExpenseClaimCommandHandler submitExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        return new SubmitExpenseClaimCommandHandler(support);
    }

    @Bean
    ApproveExpenseClaimByManagerCommandHandler approveExpenseClaimByManagerCommandHandler(
            FinalApprovalCoordinator coordinator) {
        return new ApproveExpenseClaimByManagerCommandHandler(coordinator);
    }

    @Bean
    ApproveExpenseClaimByFinanceCommandHandler approveExpenseClaimByFinanceCommandHandler(
            FinalApprovalCoordinator coordinator) {
        return new ApproveExpenseClaimByFinanceCommandHandler(coordinator);
    }

    @Bean
    FinalApprovalExecutor finalApprovalExecutor(
            ExpenseClaimRepository repository,
            ApprovedExpenseAmountPort approvedExpenseAmountPort,
            ReimbursementProcessPort reimbursementProcessPort) {
        return new FinalApprovalExecutor(
                repository,
                approvedExpenseAmountPort,
                reimbursementProcessPort,
                new MonthlyExpenseLimitPolicy(Money.cny("10000.00")),
                BUSINESS_ZONE);
    }

    @Bean
    MonthlyLimitGuard monthlyLimitGuard(
            LockExecutor lockExecutor,
            TransactionRunner transactionRunner,
            Clock applicationClock,
            FinalApprovalExecutor finalApprovalExecutor) {
        return new MonthlyLimitGuard(
                lockExecutor,
                transactionRunner,
                applicationClock,
                BUSINESS_ZONE,
                Duration.ofSeconds(2),
                finalApprovalExecutor);
    }

    @Bean
    FinalApprovalCoordinator finalApprovalCoordinator(
            ExpenseClaimRepository repository,
            TransactionRunner transactionRunner,
            Clock applicationClock,
            MonthlyLimitGuard monthlyLimitGuard) {
        return new FinalApprovalCoordinator(repository, transactionRunner, applicationClock, monthlyLimitGuard);
    }

    @Bean
    ExpenseClaimApprovedExternalizer expenseClaimApprovedExternalizer() {
        return new ExpenseClaimApprovedExternalizer();
    }

    @Bean
    RejectExpenseClaimCommandHandler rejectExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        return new RejectExpenseClaimCommandHandler(support);
    }

    @Bean
    ReopenExpenseClaimCommandHandler reopenExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        return new ReopenExpenseClaimCommandHandler(support);
    }

    @Bean
    WithdrawExpenseClaimCommandHandler withdrawExpenseClaimCommandHandler(ExpenseClaimCommandSupport support) {
        return new WithdrawExpenseClaimCommandHandler(support);
    }

    @Bean
    ExpenseClaimQueryService expenseClaimQueryUseCase(ExpenseClaimViewPort viewPort) {
        return new ExpenseClaimQueryService(viewPort);
    }

    @Bean
    PaymentResultProjector paymentResultProjector(
            InboxTemplate inboxTemplate,
            PaymentStatusProjectionPort projectionPort,
            ReimbursementProcessPort reimbursementProcessPort) {
        return new PaymentResultProjector(inboxTemplate, projectionPort, reimbursementProcessPort);
    }

    @Bean
    ReimbursementTaskService reimbursementTaskService(
            PaymentStatusProjectionPort projectionPort,
            ReimbursementRecordPort reimbursementRecordPort,
            ReimbursementProperties reimbursementProperties,
            Clock applicationClock) {
        return new ReimbursementTaskService(
                projectionPort,
                reimbursementRecordPort,
                reimbursementProperties.paymentResultTimeout(),
                applicationClock);
    }

    @Bean
    ReimbursementOperationsService reimbursementOperations(ReimbursementProcessPort processPort) {
        return new ReimbursementOperationsService(processPort);
    }
}
