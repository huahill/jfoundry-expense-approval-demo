package io.github.xfoundries.demo.expenseapproval.domain.model;

import io.huahill.jfoundry.domain.specification.Specification;
import io.huahill.jfoundry.domain.statemachine.StateMachine;
import io.huahill.jfoundry.domain.statemachine.StateMachineBuilder;

/// The expense claim lifecycle as one transition table.
/// <p>
/// Every state change of an {@link ExpenseClaim} goes through {@link #LIFECYCLE}: an event that has no edge
/// for the current state is a state conflict, and a guard that rejects the facts is a rule violation with a
/// stable code. The aggregate owns the current state and applies the accepted target; the table never
/// mutates anything.
public final class ClaimTransitions {

    /// Only the claimant may perform the event.
    public static final String CLAIMANT_ONLY = "claim.action.claimant_only";
    /// A claim needs at least one expense item before it can be submitted.
    public static final String ITEM_REQUIRED = "claim.submit.item_required";
    /// An approver cannot approve or reject their own claim.
    public static final String SELF_APPROVAL_FORBIDDEN = "claim.approval.self_approval_forbidden";
    /// A claim above the threshold must go on to finance approval after the manager approval.
    public static final String FINANCE_APPROVAL_REQUIRED = "claim.approval.finance_approval_required";
    /// A claim at or below the threshold is complete after the manager approval.
    public static final String FINANCE_APPROVAL_NOT_REQUIRED = "claim.approval.finance_not_required";

    /// Immutable facts copied from the aggregate and the command. Guards only read them.
    ///
    /// @param actedByClaimant whether the acting user is the claimant
    /// @param hasItems whether the claim contains at least one expense item
    /// @param financeApprovalRequired whether the claim total exceeds the finance threshold
    public record ClaimFacts(boolean actedByClaimant, boolean hasItems, boolean financeApprovalRequired) {
    }

    private static final Specification<ClaimFacts> ACTED_BY_CLAIMANT = ClaimFacts::actedByClaimant;
    private static final Specification<ClaimFacts> ACTED_BY_APPROVER = ACTED_BY_CLAIMANT.not();
    private static final Specification<ClaimFacts> FINANCE_APPROVAL_NEEDED = ClaimFacts::financeApprovalRequired;
    private static final Specification<ClaimFacts> FINANCE_APPROVAL_OPTIONAL = FINANCE_APPROVAL_NEEDED.not();

    /// The shared transition table. Keys are enum constants and the guards are pure, so one instance
    /// serves every claim.
    public static final StateMachine<ClaimState, ClaimEvent, ClaimFacts> LIFECYCLE =
            StateMachineBuilder.<ClaimState, ClaimEvent, ClaimFacts>builder()
                    .from(ClaimState.DRAFT).on(ClaimEvent.EDIT_ITEMS)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .to(ClaimState.DRAFT)
                    .from(ClaimState.DRAFT).on(ClaimEvent.SUBMIT)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .when(ITEM_REQUIRED, ClaimFacts::hasItems)
                        .to(ClaimState.PENDING_MANAGER)
                    .from(ClaimState.PENDING_MANAGER).on(ClaimEvent.MANAGER_APPROVE)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .when(FINANCE_APPROVAL_REQUIRED, FINANCE_APPROVAL_NEEDED)
                        .to(ClaimState.PENDING_FINANCE)
                    .from(ClaimState.PENDING_MANAGER).on(ClaimEvent.MANAGER_FINAL_APPROVE)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .when(FINANCE_APPROVAL_NOT_REQUIRED, FINANCE_APPROVAL_OPTIONAL)
                        .to(ClaimState.APPROVED)
                    .from(ClaimState.PENDING_FINANCE).on(ClaimEvent.FINANCE_APPROVE)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .to(ClaimState.APPROVED)
                    .from(ClaimState.PENDING_MANAGER).on(ClaimEvent.REJECT)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .to(ClaimState.REJECTED)
                    .from(ClaimState.PENDING_FINANCE).on(ClaimEvent.REJECT)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .to(ClaimState.REJECTED)
                    .from(ClaimState.REJECTED).on(ClaimEvent.REOPEN)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .to(ClaimState.DRAFT)
                    .from(ClaimState.PENDING_MANAGER).on(ClaimEvent.WITHDRAW)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .to(ClaimState.WITHDRAWN)
                    .from(ClaimState.PENDING_FINANCE).on(ClaimEvent.WITHDRAW)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .to(ClaimState.WITHDRAWN)
                    .build();

    private ClaimTransitions() {
    }

    /// The manager approval event that matches the claim's finance threshold.
    public static ClaimEvent managerApproval(boolean financeApprovalRequired) {
        return financeApprovalRequired ? ClaimEvent.MANAGER_APPROVE : ClaimEvent.MANAGER_FINAL_APPROVE;
    }
}
