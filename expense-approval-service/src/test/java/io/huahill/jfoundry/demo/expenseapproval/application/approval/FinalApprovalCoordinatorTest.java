package io.huahill.jfoundry.demo.expenseapproval.application.approval;

import java.math.BigDecimal;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import io.huahill.jfoundry.demo.expenseapproval.application.approval.port.out.ApprovedExpenseAmountPort;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItem;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.policy.MonthlyExpenseLimitExceeded;
import io.huahill.jfoundry.demo.expenseapproval.domain.policy.MonthlyExpenseLimitPolicy;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.lock.DistributedLockClient;
import io.huahill.jfoundry.application.ApplicationService;
import io.huahill.jfoundry.application.lock.LockExecutor;
import io.huahill.jfoundry.application.lock.LockHandle;
import io.huahill.jfoundry.application.transaction.TransactionCallback;
import io.huahill.jfoundry.application.transaction.TransactionOptions;
import io.huahill.jfoundry.application.transaction.TransactionRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FinalApprovalCoordinatorTest {

    private static final Instant NOW = Instant.parse("2026-07-31T16:30:00Z");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final UserId EMPLOYEE = UserId.of("employee-1");
    private static final ApprovalActor MANAGER = new ApprovalActor("manager-1", ApprovalRole.MANAGER);

    @Mock ExpenseClaimRepository repository;
    @Mock ApprovedExpenseAmountPort approvedExpenseAmountPort;
    @Mock ReimbursementProcessPort reimbursementPort;
    private List<String> boundaries;
    private RecordingTransactionRunner transactions;
    private FinalApprovalCoordinator coordinator;

    @BeforeEach
    void setUp() {
        boundaries = new ArrayList<>();
        transactions = new RecordingTransactionRunner(boundaries);
        DistributedLockClient client = (key, options) -> {
            boundaries.add("lock:" + key.value());
            return new LockHandle(key, true, () -> boundaries.add("unlock:" + key.value()));
        };
        LockExecutor locks = LockExecutor.create(client);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        coordinator = new FinalApprovalCoordinator(
                repository,
                transactions,
                clock,
                new MonthlyLimitGuard(
                        locks,
                        transactions,
                        clock,
                        BUSINESS_ZONE,
                        Duration.ofSeconds(2),
                        new FinalApprovalExecutor(
                                repository,
                                approvedExpenseAmountPort,
                                reimbursementPort,
                                new MonthlyExpenseLimitPolicy(Money.cny("10000.00")),
                                BUSINESS_ZONE)));
    }

    @Test
    void participatesInApplicationServiceDomainEventDispatch() {
        assertThat(FinalApprovalCoordinator.class.isAnnotationPresent(ApplicationService.class)).isTrue();
        assertThat(Modifier.isFinal(FinalApprovalCoordinator.class.getModifiers())).isFalse();
    }

    @Test
    void finalManagerApprovalChecksLimitAndPersistsTheAggregateInsideTheLock() {
        ExpenseClaim claim = submittedClaim("claim-low", "2000.00");
        when(repository.findById(claim.id())).thenReturn(claim);
        when(approvedExpenseAmountPort.totalApproved(any(), any(), any()))
                .thenReturn(Money.cny("7000.00"));

        coordinator.approveByManager(
                new ApproveExpenseClaimByManagerCommand(MANAGER, ClaimId.of(claim.id().value())));

        assertThat(claim.state()).isEqualTo(ClaimState.APPROVED);
        assertThat(boundaries).containsExactly(
                "transaction",
                "lock:expense-approval:monthly-limit:employee-1:2026-08",
                "transaction",
                "unlock:expense-approval:monthly-limit:employee-1:2026-08");
        verify(repository).modify(claim);
        // The reimbursement starts in the same transaction as the final approval.
        verify(reimbursementPort).start(claim.id(), NOW);
    }

    @Test
    void limitFailureLeavesClaimPendingAndWritesNothing() {
        ExpenseClaim claim = submittedClaim("claim-over-limit", "2000.01");
        claim.approveByManager(UserId.of(MANAGER.userId()), NOW.minusSeconds(1));
        ApprovalActor finance = new ApprovalActor("finance-1", ApprovalRole.FINANCE);
        when(repository.findById(claim.id())).thenReturn(claim);
        when(approvedExpenseAmountPort.totalApproved(any(), any(), any()))
                .thenReturn(Money.cny("8000.00"));

        assertThatThrownBy(() -> coordinator.approveByFinance(
                new ApproveExpenseClaimByFinanceCommand(finance, ClaimId.of(claim.id().value()))))
                .isInstanceOf(MonthlyExpenseLimitExceeded.class);

        assertThat(claim.state()).isEqualTo(ClaimState.PENDING_FINANCE);
        verify(repository, never()).modify(claim);
    }

    @Test
    void highValueManagerApprovalOnlyRoutesToFinance() {
        ExpenseClaim claim = submittedClaim("claim-high", "2000.01");
        when(repository.findById(claim.id())).thenReturn(claim);

        coordinator.approveByManager(
                new ApproveExpenseClaimByManagerCommand(MANAGER, ClaimId.of(claim.id().value())));

        assertThat(claim.state()).isEqualTo(ClaimState.PENDING_FINANCE);
        assertThat(boundaries).containsExactly("transaction", "transaction");
        verify(repository).modify(claim);
        verify(approvedExpenseAmountPort, never()).totalApproved(any(), any(), any());
        // Only a final approval starts the reimbursement.
        verify(reimbursementPort, never()).start(any(), any());
    }

    private static ExpenseClaim submittedClaim(String id, String amount) {
        ExpenseClaim claim = ExpenseClaim.draft(
                ExpenseClaimId.of(id), EMPLOYEE, "Customer visit", NOW.minusSeconds(3));
        claim.addItem(EMPLOYEE, new ExpenseItem(
                ExpenseItemId.of("item-" + id), LocalDate.of(2026, 7, 10),
                ExpenseCategory.TRAVEL, Money.positiveCny(new BigDecimal(amount)),
                "Taxi", "receipt-1"), NOW.minusSeconds(2));
        claim.submit(EMPLOYEE, NOW.minusSeconds(1));
        return claim;
    }

    private static final class RecordingTransactionRunner implements TransactionRunner {

        private final List<String> boundaries;

        private RecordingTransactionRunner(List<String> boundaries) {
            this.boundaries = boundaries;
        }

        @Override
        public <T> T call(TransactionOptions options, TransactionCallback<T> callback) {
            boundaries.add("transaction");
            return callback.execute();
        }
    }
}
