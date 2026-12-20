package io.github.xfoundries.demo.expenseapproval.domain.model;

/// A lifecycle command the claimant or an approver performs on an expense claim.
public enum ClaimEvent {
    EDIT_ITEMS,
    SUBMIT,
    /// Manager approval of a claim above the finance threshold; finance approval is still pending.
    MANAGER_APPROVE,
    /// Manager approval of a claim at or below the finance threshold; it completes the approval.
    MANAGER_FINAL_APPROVE,
    FINANCE_APPROVE,
    REJECT,
    REOPEN,
    WITHDRAW
}
