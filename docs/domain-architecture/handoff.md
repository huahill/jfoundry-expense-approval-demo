# Domain Architecture Handoff

- Lineage: `da-lineage-expense-approval-demo-hexagonal-mybatis-plus`
- Handoff: `da-handoff-expense-approval-demo-hexagonal-mybatis-plus-r1`
- Revision: `1` (final; active)
- Outcome: Record the domain, architecture and jFoundry decisions of the expense approval demo on branch hexagonal/mybatis-plus so that later changes start from them.
- Scope: bounded-context / both

## Planning Readiness

- Status: **ready**
- Next owner: user
- Next step: The demo is implemented and verified. Pick an open question from docs/domain-architecture/03-architecture-guidance.md, or a new requirement, and plan it from these records.

## Phases

- `domain-modeling`: **completed**
- `architecture-guidance`: **completed**
- `jfoundry-implementation-guidance`: **completed**; applicability=applicable
- `vadmin-implementation-guidance`: **not-applicable**; applicability=not-applicable; The demo has no administration user interface and does not use VAdmin.

## Blockers

- None

## Decisions

- Confirmed `style`: Hexagonal with native jMolecules annotations; one architectural unit `expenseapproval`.
- Confirmed `unit-exposure`: outside code may name the unit's primary ports only.
- Confirmed `composition-root`: The composition root lives outside the unit in `io.huahill.jfoundry.demo.boot`; it is excluded from the unit boundary check only.
- Confirmed `runtime-neutrality`: The application core does not depend on Spring, Jakarta, MyBatis-Plus, Quarkus or Helidon types; a project rule enforces it.
- Confirmed `production-scope`: Architecture rules analyze production classes only; fixtures and AOT-generated class files are excluded.
- Confirmed `persistence`: Aggregate persistence uses MyBatis-Plus behind the domain repository.
- Confirmed `messaging`: Outbox carries integration events, Inbox deduplicates payment results, and the reimbursement runs on the jFoundry workflow engine behind application contracts.
- Confirmed `claim-lifecycle`: The claim lifecycle is one transition table; final approval is the claim's last change and starts the reimbursement.

## Artifacts

- `domain-modeling-result` (result): `docs/domain-architecture/01-domain-modeling.md`; classification=public
- `architecture-guidance-result` (result): `docs/domain-architecture/03-architecture-guidance.md`; classification=public
- `jfoundry-implementation-guidance-result` (result): `docs/domain-architecture/04-jfoundry-implementation-guidance.md`; classification=public

## Open Questions

- Inbound access policy: move the code to port-only access and adopt jFoundry's unit-structure rules (a role on every application package and at most seven constructor parameters included), record direct application access instead and adopt only the rules that do not depend on that policy, or keep all of them out of the demo?
- The adapter placement rules have no counterexample fixtures yet.
- Whether a withdrawn claim may return to DRAFT is not stated; the transition table says no.

## Invalidation

- None
