package io.github.xfoundries.demo.expenseapproval.domain.model;

import io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.ClaimFacts;
import io.huahill.jfoundry.domain.exception.DomainRuleViolationException;
import io.huahill.jfoundry.domain.exception.DomainStateException;
import io.huahill.jfoundry.domain.statemachine.TransitionResult;
import io.huahill.jfoundry.test.StateMachineDiagram;
import org.junit.jupiter.api.Test;

import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.EDIT_ITEMS;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.FINANCE_APPROVE;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.MANAGER_APPROVE;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.MANAGER_FINAL_APPROVE;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.REJECT;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.REOPEN;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.SUBMIT;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimEvent.WITHDRAW;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimState.APPROVED;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimState.DRAFT;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimState.PENDING_FINANCE;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimState.PENDING_MANAGER;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimState.REJECTED;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimState.WITHDRAWN;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.CLAIMANT_ONLY;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.FINANCE_APPROVAL_NOT_REQUIRED;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.FINANCE_APPROVAL_REQUIRED;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.ITEM_REQUIRED;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.LIFECYCLE;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.SELF_APPROVAL_FORBIDDEN;
import static io.github.xfoundries.demo.expenseapproval.domain.model.ClaimTransitions.managerApproval;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClaimTransitionsTest {

    private static final ClaimFacts CLAIMANT_WITH_ITEMS = new ClaimFacts(true, true, false);
    private static final ClaimFacts OTHER_APPROVER = new ClaimFacts(false, true, false);

    @Test
    void everyStateIsReachableFromDraft() {
        assertThat(LIFECYCLE.reachableFrom(DRAFT)).containsExactlyInAnyOrder(ClaimState.values());
    }

    @Test
    void managerApprovalFollowsTheFinanceThreshold() {
        ClaimFacts aboveThreshold = new ClaimFacts(false, true, true);

        assertThat(LIFECYCLE.fire(PENDING_MANAGER, managerApproval(true), aboveThreshold))
                .isEqualTo(PENDING_FINANCE);
        assertThat(LIFECYCLE.fire(PENDING_MANAGER, managerApproval(false), OTHER_APPROVER))
                .isEqualTo(APPROVED);

        // Firing the manager event that does not match the threshold is rejected with the routing rule.
        assertThat(rejectionCode(PENDING_MANAGER, MANAGER_FINAL_APPROVE, aboveThreshold))
                .isEqualTo(FINANCE_APPROVAL_NOT_REQUIRED);
        assertThat(rejectionCode(PENDING_MANAGER, MANAGER_APPROVE, OTHER_APPROVER))
                .isEqualTo(FINANCE_APPROVAL_REQUIRED);
    }

    @Test
    void undefinedEdgesAreStateConflicts() {
        TransitionResult<ClaimState> result = LIFECYCLE.tryFire(APPROVED, REOPEN, CLAIMANT_WITH_ITEMS);

        assertThat(result.allowed()).isFalse();
        assertThat(result.rejectionCode()).contains("statemachine.transition.undefined");
        assertThatThrownBy(result::targetOrThrow)
                .isInstanceOfSatisfying(DomainStateException.class, failure ->
                        assertThat(failure.problemCode()).contains("statemachine.transition.undefined"));
    }

    @Test
    void theFirstFailedGuardDecidesTheRejectionCode() {
        // A stranger submitting an empty claim fails the claimant rule before the item rule.
        assertThat(rejectionCode(DRAFT, SUBMIT, new ClaimFacts(false, false, false)))
                .isEqualTo(CLAIMANT_ONLY);
        assertThat(rejectionCode(DRAFT, SUBMIT, new ClaimFacts(true, false, false)))
                .isEqualTo(ITEM_REQUIRED);
        assertThat(rejectionCode(PENDING_FINANCE, FINANCE_APPROVE, new ClaimFacts(true, true, true)))
                .isEqualTo(SELF_APPROVAL_FORBIDDEN);

        assertThatThrownBy(() -> LIFECYCLE.fire(DRAFT, SUBMIT, new ClaimFacts(true, false, false)))
                .isInstanceOfSatisfying(DomainRuleViolationException.class, failure ->
                        assertThat(failure.problemCode()).contains(ITEM_REQUIRED));
    }

    @Test
    void availableEventsPreviewWhatAnActorMayDoNext() {
        assertThat(LIFECYCLE.availableEvents(DRAFT, new ClaimFacts(true, false, false)))
                .containsExactly(EDIT_ITEMS);
        assertThat(LIFECYCLE.availableEvents(DRAFT, CLAIMANT_WITH_ITEMS))
                .containsExactly(EDIT_ITEMS, SUBMIT);
        assertThat(LIFECYCLE.availableEvents(PENDING_MANAGER, OTHER_APPROVER))
                .containsExactly(MANAGER_FINAL_APPROVE, REJECT);
        assertThat(LIFECYCLE.availableEvents(PENDING_MANAGER, CLAIMANT_WITH_ITEMS))
                .containsExactly(WITHDRAW);
        assertThat(LIFECYCLE.availableEvents(REJECTED, CLAIMANT_WITH_ITEMS)).containsExactly(REOPEN);
        assertThat(LIFECYCLE.availableEvents(WITHDRAWN, CLAIMANT_WITH_ITEMS)).isEmpty();
    }

    @Test
    void diagramSnapshotMatchesTheDeclaredLifecycle() {
        assertThat(StateMachineDiagram.mermaid(LIFECYCLE)).isEqualTo("""
                stateDiagram-v2
                    DRAFT --> DRAFT : EDIT_ITEMS
                    DRAFT --> PENDING_MANAGER : SUBMIT
                    PENDING_MANAGER --> PENDING_FINANCE : MANAGER_APPROVE
                    PENDING_MANAGER --> APPROVED : MANAGER_FINAL_APPROVE
                    PENDING_FINANCE --> APPROVED : FINANCE_APPROVE
                    PENDING_MANAGER --> REJECTED : REJECT
                    PENDING_FINANCE --> REJECTED : REJECT
                    REJECTED --> DRAFT : REOPEN
                    PENDING_MANAGER --> WITHDRAWN : WITHDRAW
                    PENDING_FINANCE --> WITHDRAWN : WITHDRAW
                """);
    }

    private static String rejectionCode(ClaimState state, ClaimEvent event, ClaimFacts facts) {
        return LIFECYCLE.tryFire(state, event, facts).rejectionCode().orElseThrow();
    }
}
