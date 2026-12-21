package io.huahill.jfoundry.demo.expenseapproval.application.claim.command.handler;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalActor;
import io.huahill.jfoundry.demo.expenseapproval.application.identity.port.in.ApprovalRole;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.AddExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByFinanceCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ApproveExpenseClaimByManagerCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.FinalApprovalCoordinator;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RejectExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.RemoveExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ReopenExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.SubmitExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.UpdateExpenseItemCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.WithdrawExpenseClaimCommand;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ClaimId;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.port.in.ItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ClaimState;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.ExpenseCategory;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaim;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseClaimId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItem;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseItemId;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.Money;
import io.huahill.jfoundry.demo.expenseapproval.domain.model.UserId;
import io.huahill.jfoundry.demo.expenseapproval.domain.repository.ExpenseClaimRepository;
import io.huahill.jfoundry.application.exception.InvalidArgumentException;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseClaimCommandHandlersTest {

    private static final Instant NOW = Instant.parse("2026-07-12T08:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final UserId EMPLOYEE_ID = UserId.of("employee-1");
    private static final ApprovalActor EMPLOYEE = new ApprovalActor("employee-1", ApprovalRole.EMPLOYEE);
    private static final ApprovalActor MANAGER = new ApprovalActor("manager-1", ApprovalRole.MANAGER);
    private static final ApprovalActor FINANCE = new ApprovalActor("finance-1", ApprovalRole.FINANCE);

    @Mock
    private ExpenseClaimRepository repository;

    @Mock
    private FinalApprovalCoordinator finalApprovalCoordinator;

    private final TransactionRunner transactions = new TransactionRunner() {
        @Override
        public <T> T call(TransactionOptions options, TransactionCallback<T> callback) {
            return callback.execute();
        }
    };

    private ExpenseClaimCommandSupport support;

    @BeforeEach
    void setUp() {
        support = new ExpenseClaimCommandSupport(repository, CLOCK, transactions);
    }

    @Test
    void itemHandlersLoadMutateAndSaveTheAggregate() {
        ExpenseClaim claim = ExpenseClaim.draft(
                ExpenseClaimId.of("claim-items"), EMPLOYEE_ID, "Visit", NOW.minusSeconds(1));
        when(repository.findById(claim.id())).thenReturn(claim);

        ItemId itemId = new AddExpenseItemCommandHandler(support).addItem(
                new AddExpenseItemCommand(EMPLOYEE, ClaimId.of(claim.id().value()), LocalDate.of(2026, 7, 10),
                        ExpenseCategory.TRAVEL, new BigDecimal("10.00"), "Taxi", null));
        new UpdateExpenseItemCommandHandler(support).updateItem(
                new UpdateExpenseItemCommand(EMPLOYEE, ClaimId.of(claim.id().value()), itemId,
                        LocalDate.of(2026, 7, 11), ExpenseCategory.MEAL,
                        new BigDecimal("20.00"), "Dinner", "receipt-1"));
        new RemoveExpenseItemCommandHandler(support).removeItem(
                new RemoveExpenseItemCommand(EMPLOYEE, ClaimId.of(claim.id().value()), itemId));

        assertThat(claim.items()).isEmpty();
        verify(repository, times(3)).modify(claim);
    }

    @Test
    void employeeLifecycleHandlersPreserveStateTransitions() {
        ExpenseClaim withdrawn = draftWithItem("claim-withdraw", "100.00");
        ExpenseClaim rejected = submittedClaim("claim-reopen", "100.00");
        rejected.reject(UserId.of(MANAGER.userId()),
                io.huahill.jfoundry.demo.expenseapproval.domain.model.RejectionReason.of("Fix it"),
                NOW.minusMillis(500));
        when(repository.findById(withdrawn.id())).thenReturn(withdrawn);
        when(repository.findById(rejected.id())).thenReturn(rejected);

        new SubmitExpenseClaimCommandHandler(support).submit(
                new SubmitExpenseClaimCommand(EMPLOYEE, ClaimId.of(withdrawn.id().value())));
        new WithdrawExpenseClaimCommandHandler(support).withdraw(
                new WithdrawExpenseClaimCommand(EMPLOYEE, ClaimId.of(withdrawn.id().value())));
        new ReopenExpenseClaimCommandHandler(support).reopen(
                new ReopenExpenseClaimCommand(EMPLOYEE, ClaimId.of(rejected.id().value())));

        assertThat(withdrawn.state()).isEqualTo(ClaimState.WITHDRAWN);
        assertThat(rejected.state()).isEqualTo(ClaimState.DRAFT);
        verify(repository, times(2)).modify(withdrawn);
        verify(repository).modify(rejected);
    }

    @Test
    void approvalHandlersDelegateToTheCoordinatorWithoutOwningTheTransaction() {
        ClaimId id = ClaimId.of("claim-1");
        ApproveExpenseClaimByManagerCommand manager =
                new ApproveExpenseClaimByManagerCommand(MANAGER, id);
        ApproveExpenseClaimByFinanceCommand finance =
                new ApproveExpenseClaimByFinanceCommand(FINANCE, id);

        new ApproveExpenseClaimByManagerCommandHandler(finalApprovalCoordinator).approveByManager(manager);
        new ApproveExpenseClaimByFinanceCommandHandler(finalApprovalCoordinator).approveByFinance(finance);

        verify(finalApprovalCoordinator).approveByManager(manager);
        verify(finalApprovalCoordinator).approveByFinance(finance);
    }

    @Test
    void rejectionRoleMustMatchCurrentApprovalStage() {
        ExpenseClaim claim = submittedClaim("claim-reject", "2000.01");
        when(repository.findById(claim.id())).thenReturn(claim);
        RejectExpenseClaimCommandHandler handler = new RejectExpenseClaimCommandHandler(support);

        assertThatThrownBy(() -> handler.reject(
                new RejectExpenseClaimCommand(FINANCE, ClaimId.of(claim.id().value()), "Missing receipt")))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessageContaining("MANAGER");

        handler.reject(new RejectExpenseClaimCommand(MANAGER, ClaimId.of(claim.id().value()), "Missing receipt"));
        assertThat(claim.state()).isEqualTo(ClaimState.REJECTED);
        verify(repository).modify(claim);
    }

    private static ExpenseClaim submittedClaim(String claimId, String amount) {
        ExpenseClaim claim = draftWithItem(claimId, amount);
        claim.submit(EMPLOYEE_ID, NOW.minusSeconds(1));
        return claim;
    }

    private static ExpenseClaim draftWithItem(String claimId, String amount) {
        ExpenseClaim claim = ExpenseClaim.draft(
                ExpenseClaimId.of(claimId), EMPLOYEE_ID, "Customer visit", NOW.minusSeconds(3));
        claim.addItem(
                EMPLOYEE_ID,
                new ExpenseItem(
                        ExpenseItemId.of("item-" + claimId),
                        LocalDate.of(2026, 7, 10),
                        io.huahill.jfoundry.demo.expenseapproval.domain.model.ExpenseCategory.TRAVEL,
                        Money.positiveCny(new BigDecimal(amount)),
                        "Taxi",
                        "receipt-1"),
                NOW.minusSeconds(2));
        return claim;
    }
}
