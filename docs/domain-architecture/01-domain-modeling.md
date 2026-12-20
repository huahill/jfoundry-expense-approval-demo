# Domain Modeling

Business meaning of the expense approval demo. Each item keeps its status and evidence:

- `confirmed`: the project's README states the rule, or the owner accepted it when the demo was
  built;
- `inferred`: the code shows the rule, but nobody stated it as a business rule;
- `proposed`: a recommendation that has not been accepted.

Where the meaning lives in code is decided in
[03-architecture-guidance.md](03-architecture-guidance.md).

## Scope

- **Subdomain**: expense approval. It is the core domain of this demo; the demo keeps only the
  complexity needed to validate an architecture path.
- **Bounded Context**: Expense Approval, one context. It publishes integration events and consumes
  payment results from a payment processor that is outside the context.
- **Modeling depth**: tactical. One context needs no context map.

## Ubiquitous Language

| Term | Meaning | Status | Evidence |
|---|---|---|---|
| Expense Claim | One employee's request to be reimbursed for a set of expense items. | confirmed | README, "Each mechanism has a distinct responsibility" |
| Claimant | The employee who owns a claim. Only the claimant edits, submits, reopens and withdraws it. | confirmed | README, "Claim Lifecycle" |
| Expense Item | One expense of a claim: amount and category. | confirmed | README, package layout of `domain` |
| Money | An amount with a currency; the demo uses CNY. | confirmed | README, "The default business rules" |
| Approver | A manager or finance employee who approves or rejects a claim that is not their own. | confirmed | README, "Claim Lifecycle" |
| Claim State | `DRAFT`, `PENDING_MANAGER`, `PENDING_FINANCE`, `APPROVED`, `REJECTED`, `WITHDRAWN`. | confirmed | `ClaimTransitionsTest` pins the declared edges |
| Final approval | The last approval of a claim: by finance, or by the manager when the claim is small. After it the claim does not change. | confirmed | README, "Reimbursement workflow" |
| Monthly expense limit | The total that one employee may have finally approved in one month; `10,000.00 CNY` by default. | confirmed | README, "The default business rules" |
| Payment result | The payment processor's answer for a reimbursement: paid or failed. It is a fact for readers, not a claim state. | confirmed | README, "Each mechanism has a distinct responsibility" |
| Reimbursement | The process between final approval and the settled payment. | confirmed | README, "Reimbursement workflow" |

## Invariants and Lifecycle Rules

| Rule | Status | Evidence |
|---|---|---|
| Only the claimant edits the items, submits, reopens and withdraws a claim. | confirmed | README, "Claim Lifecycle"; `ClaimTransitions.LIFECYCLE` |
| A claim needs at least one expense item before it can be submitted. | confirmed | `ClaimTransitions.LIFECYCLE` |
| Nobody approves or rejects their own claim. | confirmed | `ClaimTransitions.LIFECYCLE` |
| A claim above the finance threshold goes on to finance approval; a claim at or below it is complete after the manager approval. | confirmed | `ClaimTransitions.LIFECYCLE` |
| The monthly limit counts finally approved amounts of one employee in one month; a claim that would exceed it is rejected. | confirmed | README, "Each mechanism has a distinct responsibility" |
| A rejected claim returns to `DRAFT` when the claimant reopens it. | confirmed | `ClaimTransitions.LIFECYCLE` |
| A withdrawn claim is final: no event leaves `WITHDRAWN`. | inferred | `ClaimTransitions.LIFECYCLE` has no outgoing edge |
| An approved claim does not change any more; later facts belong to the reimbursement. | confirmed | README, "Reimbursement workflow" |

Every state change goes through one transition table. An event that has no edge for the current
state is a conflict; a guard that rejects the facts is a rule violation with a stable code.

## Commands and Events

| Command | Actor | Status | Evidence |
|---|---|---|---|
| Create claim, add, update and remove item | claimant | confirmed | README, package layout of `application` |
| Submit, withdraw, reopen | claimant | confirmed | `ClaimTransitions.LIFECYCLE` |
| Approve as manager, approve as finance, reject | approver | confirmed | `ClaimTransitions.LIFECYCLE` |
| Restart the payment wait of a reimbursement | operator | confirmed | README, "Reimbursement workflow" |

| Event | Meaning | Status | Evidence |
|---|---|---|---|
| Claim finally approved | published to other systems as a versioned integration event | confirmed | README, "Complete Message Path" |
| Reimbursement paid, reimbursement payment failed | published after the reimbursement settles | confirmed | `integration-contracts` |

## External Facts and Capabilities

| Fact or capability | Meaning | Status | Evidence |
|---|---|---|---|
| Payment decision | A payment of at most `8,000.00 CNY` succeeds; a larger one fails deterministically. | confirmed | README, "The default business rules" |
| Payment results arrive more than once | The same result may be delivered again; it counts once. | confirmed | README, "Each mechanism has a distinct responsibility" |
| Payment result not arriving in time | After a timeout the reimbursement is failed with an unknown outcome. The engine does not replay an unknown outcome without evidence: an operator confirms with the payment processor and restarts the wait. | confirmed | README, "Reimbursement workflow" |
| A failed payment | A normal outcome: the reimbursement is recorded as failed, nothing is retried and the approval stays. | confirmed | README, "Reimbursement workflow" |

## Open Questions

- Whether a withdrawn claim should ever return to `DRAFT` is not stated; the table says no
  (inferred).
- The business meaning of the finance threshold is not stated; only that one exists.
