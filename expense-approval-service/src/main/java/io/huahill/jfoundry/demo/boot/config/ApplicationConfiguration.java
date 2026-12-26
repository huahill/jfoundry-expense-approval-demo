package io.huahill.jfoundry.demo.boot.config;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalCoordinator;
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
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.ExpenseClaimViewReader;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.ApprovedExpenseAmountReader;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.ExpenseClaimApprovedExternalizer;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.PaymentResultProjector;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.PaymentStatusProjectionStore;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementOperationsService;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementProcess;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementRecordStore;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementTaskService;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.query.ExpenseClaimQueryService;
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
    FinalApprovalCoordinator finalApprovalCoordinator(
            ExpenseClaimRepository repository,
            ApprovedExpenseAmountReader approvedExpenseAmountReader,
            ReimbursementProcess reimbursementProcess,
            LockExecutor lockExecutor,
            TransactionRunner transactionRunner,
            Clock applicationClock) {
        return new FinalApprovalCoordinator(
                repository,
                approvedExpenseAmountReader,
                reimbursementProcess,
                new MonthlyExpenseLimitPolicy(Money.cny("10000.00")),
                lockExecutor,
                transactionRunner,
                applicationClock,
                ZoneId.of("Asia/Shanghai"),
                Duration.ofSeconds(2));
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
    ExpenseClaimQueryService expenseClaimQueries(ExpenseClaimViewReader viewReader) {
        return new ExpenseClaimQueryService(viewReader);
    }

    @Bean
    PaymentResultProjector paymentResultProjector(
            InboxTemplate inboxTemplate,
            PaymentStatusProjectionStore projectionStore,
            ReimbursementProcess reimbursementProcess) {
        return new PaymentResultProjector(inboxTemplate, projectionStore, reimbursementProcess);
    }

    @Bean
    ReimbursementTaskService reimbursementTaskService(
            PaymentStatusProjectionStore projectionStore,
            ReimbursementRecordStore reimbursementRecordStore,
            ReimbursementProperties reimbursementProperties,
            Clock applicationClock) {
        return new ReimbursementTaskService(
                projectionStore,
                reimbursementRecordStore,
                reimbursementProperties.paymentResultTimeout(),
                applicationClock);
    }

    @Bean
    ReimbursementOperationsService reimbursementOperations(ReimbursementProcess reimbursementProcess) {
        return new ReimbursementOperationsService(reimbursementProcess);
    }
}
