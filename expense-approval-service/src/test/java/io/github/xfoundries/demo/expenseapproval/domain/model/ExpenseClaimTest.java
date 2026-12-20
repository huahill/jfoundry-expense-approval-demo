package io.github.xfoundries.demo.expenseapproval.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;

import io.huahill.jfoundry.domain.exception.DomainRuleViolationException;
import io.huahill.jfoundry.domain.exception.DomainStateException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseClaimTest {

    private static final Instant NOW = Instant.parse("2026-07-12T08:00:00Z");
    private static final UserId EMPLOYEE = UserId.of("employee-1");
    private static final UserId OTHER_EMPLOYEE = UserId.of("employee-2");
    private static final UserId MANAGER = UserId.of("manager-1");
    private static final UserId FINANCE = UserId.of("finance-1");

    @Test
    void domainAggregateDoesNotContainPersistenceVersion() {
        assertThat(Arrays.stream(ExpenseClaim.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName))
                .doesNotContain("version");
    }

    @Test
    void expenseItemAmountMustBePositiveCny() {
        assertThatThrownBy(() -> Money.positiveCny(BigDecimal.ZERO))
                .isInstanceOf(DomainRuleViolationException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void totalIsCalculatedFromItems() {
        ExpenseClaim claim = draft();

        claim.addItem(EMPLOYEE, item("item-1", "120.50"), NOW.plusSeconds(1));
        claim.addItem(EMPLOYEE, item("item-2", "79.50"), NOW.plusSeconds(2));

        assertThat(claim.total()).isEqualTo(Money.cny("200.00"));
    }

    @Test
    void onlyClaimantCanEditDraft() {
        ExpenseClaim claim = draft();

        assertThatThrownBy(() -> claim.addItem(OTHER_EMPLOYEE, item("10.00"), NOW))
                .isInstanceOfSatisfying(DomainRuleViolationException.class, failure ->
                        assertThat(failure.problemCode()).contains(ClaimTransitions.CLAIMANT_ONLY));
    }

    @Test
    void claimMustContainAnItemBeforeSubmission() {
        ExpenseClaim claim = draft();

        assertThatThrownBy(() -> claim.submit(EMPLOYEE, NOW.plusSeconds(1)))
                .isInstanceOfSatisfying(DomainRuleViolationException.class, failure ->
                        assertThat(failure.problemCode()).contains(ClaimTransitions.ITEM_REQUIRED));
    }

    @Test
    void smallClaimIsApprovedByManager() {
        ExpenseClaim claim = submitted("2000.00");

        claim.approveByManager(MANAGER, NOW.plusSeconds(2));

        assertThat(claim.state()).isEqualTo(ClaimState.APPROVED);
        assertThat(claim.completedAt()).contains(NOW.plusSeconds(2));
        assertThat(claim.actions()).extracting(ClaimAction::type)
                .containsExactly(ClaimActionType.SUBMITTED, ClaimActionType.MANAGER_APPROVED);
        assertThat(claim.drainEvents()).singleElement()
                .isInstanceOfSatisfying(ExpenseClaimApproved.class, event -> {
                    assertThat(event.claimId()).isEqualTo(claim.id());
                    assertThat(event.approvedAt()).isEqualTo(NOW.plusSeconds(2));
                });
    }

    @Test
    void highValueClaimRequiresManagerThenFinance() {
        ExpenseClaim claim = submitted("2000.01");

        claim.approveByManager(MANAGER, NOW.plusSeconds(2));
        assertThat(claim.state()).isEqualTo(ClaimState.PENDING_FINANCE);
        assertThat(claim.drainEvents()).isEmpty();

        claim.approveByFinance(FINANCE, NOW.plusSeconds(3));
        assertThat(claim.state()).isEqualTo(ClaimState.APPROVED);
        assertThat(claim.actions()).extracting(ClaimAction::resultingState)
                .containsExactly(
                        ClaimState.PENDING_MANAGER,
                        ClaimState.PENDING_FINANCE,
                        ClaimState.APPROVED);
        assertThat(claim.drainEvents()).singleElement()
                .isInstanceOfSatisfying(ExpenseClaimApproved.class, event -> {
                    assertThat(event.claimId()).isEqualTo(claim.id());
                    assertThat(event.claimantId()).isEqualTo(EMPLOYEE);
                    assertThat(event.amount()).isEqualTo(Money.cny("2000.01"));
                    assertThat(event.approvedAt()).isEqualTo(NOW.plusSeconds(3));
                });
    }

    @Test
    void currentApproverCanRejectWithReason() {
        ExpenseClaim claim = submitted("2000.01");
        claim.approveByManager(MANAGER, NOW.plusSeconds(2));

        claim.reject(FINANCE, RejectionReason.of("Missing receipt"), NOW.plusSeconds(3));

        assertThat(claim.state()).isEqualTo(ClaimState.REJECTED);
        assertThat(claim.actions().getLast().reason()).contains("Missing receipt");
    }

    @Test
    void claimantCanReopenRejectedClaimAndSubmitAgain() {
        ExpenseClaim claim = submitted("100.00");
        claim.reject(MANAGER, RejectionReason.of("Wrong category"), NOW.plusSeconds(2));

        claim.reopen(EMPLOYEE, NOW.plusSeconds(3));
        claim.updateItem(EMPLOYEE, item("120.00"), NOW.plusSeconds(4));
        claim.submit(EMPLOYEE, NOW.plusSeconds(5));

        assertThat(claim.state()).isEqualTo(ClaimState.PENDING_MANAGER);
        assertThat(claim.actions()).extracting(ClaimAction::type)
                .containsExactly(
                        ClaimActionType.SUBMITTED,
                        ClaimActionType.REJECTED,
                        ClaimActionType.REOPENED,
                        ClaimActionType.SUBMITTED);
    }

    @Test
    void claimantCanWithdrawBeforeFinalApproval() {
        ExpenseClaim claim = submitted("2000.01");
        claim.approveByManager(MANAGER, NOW.plusSeconds(2));

        claim.withdraw(EMPLOYEE, NOW.plusSeconds(3));

        assertThat(claim.state()).isEqualTo(ClaimState.WITHDRAWN);
        assertThat(claim.completedAt()).contains(NOW.plusSeconds(3));
    }

    @Test
    void claimantCannotApproveOwnClaim() {
        ExpenseClaim claim = submitted("100.00");

        assertThatThrownBy(() -> claim.approveByManager(EMPLOYEE, NOW.plusSeconds(2)))
                .isInstanceOfSatisfying(DomainRuleViolationException.class, failure ->
                        assertThat(failure.problemCode())
                                .contains(ClaimTransitions.SELF_APPROVAL_FORBIDDEN));
    }

    @Test
    void approvalStagesCannotBeSkippedOrRepeated() {
        ExpenseClaim claim = submitted("2000.01");

        assertUndefinedTransition(() -> claim.approveByFinance(FINANCE, NOW.plusSeconds(2)));

        claim.approveByManager(MANAGER, NOW.plusSeconds(2));
        assertUndefinedTransition(() -> claim.approveByManager(MANAGER, NOW.plusSeconds(3)));
    }

    @Test
    void approvedAndWithdrawnClaimsAreTerminal() {
        ExpenseClaim approved = submitted("100.00");
        approved.approveByManager(MANAGER, NOW.plusSeconds(2));
        ExpenseClaim withdrawn = submitted("100.00");
        withdrawn.withdraw(EMPLOYEE, NOW.plusSeconds(2));

        assertUndefinedTransition(() -> approved.reopen(EMPLOYEE, NOW.plusSeconds(3)));
        assertUndefinedTransition(() -> withdrawn.submit(EMPLOYEE, NOW.plusSeconds(3)));
    }

    private static void assertUndefinedTransition(ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(DomainStateException.class, failure ->
                        assertThat(failure.problemCode()).contains("statemachine.transition.undefined"));
    }

    private static ExpenseClaim draft() {
        return ExpenseClaim.draft(
                ExpenseClaimId.generate(), EMPLOYEE, "Customer visit", NOW);
    }

    private static ExpenseClaim submitted(String amount) {
        ExpenseClaim claim = draft();
        claim.addItem(EMPLOYEE, item(amount), NOW.plusMillis(1));
        claim.submit(EMPLOYEE, NOW.plusSeconds(1));
        return claim;
    }

    private static ExpenseItem item(String amount) {
        return item("item-1", amount);
    }

    private static ExpenseItem item(String id, String amount) {
        return new ExpenseItem(
                ExpenseItemId.of(id),
                LocalDate.of(2026, 7, 10),
                ExpenseCategory.TRAVEL,
                Money.positiveCny(new BigDecimal(amount)),
                "Taxi",
                "receipt-1");
    }
}
