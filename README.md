# Team Expense Approval Demo

English | [中文](README_ZH.md)

> **Current branch:** this README and the checked-out `hexagonal/mybatis-plus` branch describe the Hexagonal
> Architecture implementation. The Onion Simple implementation is maintained separately on
> [`onion/mybatis-plus`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/onion/mybatis-plus).

This is a business-light demo with a complete architecture path. It validates whether an AI agent
can use the [domain-architecture-skills](https://github.com/huahill/domain-architecture-skills) plugin and optional [jfoundry](https://github.com/huahill/jfoundry) support to move from complete
requirements through domain modeling, architecture decisions, implementation, and automated
acceptance. The project deliberately avoids expanding organization structures, approval matrices,
and other complex business concerns. On the current `hexagonal/mybatis-plus` branch, its focus is to verify that DDD,
Hexagonal Architecture, CQRS, command idempotency, Outbox, Inbox, Kafka, distributed locking, and
persistence can be combined correctly. The separate Onion branch reuses the same business and acceptance baseline to
validate Onion Simple without changing the architecture of `hexagonal/mybatis-plus`.

This project explicitly uses jfoundry to validate the plugin's `using-jfoundry` landing phase.
**jfoundry is not required by the `domain-architecture` plugin.** Projects that do not use
jfoundry can still use the domain modeling and architecture guidance capabilities independently.

## Architecture Variants

| Branch | Architecture style | Status in this README |
|--------|--------------------|-----------------------|
| `hexagonal/mybatis-plus` | Hexagonal Architecture | Current implementation on the repository's default branch; package structure and runtime descriptions below refer to this branch. |
| [`hexagonal/jpa`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/hexagonal/jpa) | Hexagonal Architecture | The same structure with JPA instead of MyBatis-Plus, with its own README. |
| [`onion/mybatis-plus`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/onion/mybatis-plus) | Onion Simple Architecture | Separately maintained validation variant with its own README and architecture vocabulary. |

Unless a section explicitly says "cross-variant" or names the Onion branch, `application`, Port,
Adapter, package, and dependency descriptions in this README refer to the current Hexagonal
`hexagonal/mybatis-plus` branch.

## Project Structure

```text
jfoundry-expense-approval-demo/
├── integration-contracts/          # Versioned cross-process contracts; no shared domain model
├── expense-approval-service/       # DDD expense service; Hexagonal on main, Onion Simple on its variant branch
├── payment-processor-simulator/    # External payment simulator with deliberately simple business logic
├── end-to-end-tests/               # Complete path through both applications and real middleware
├── AGENTS.md                       # Repository guide for coding agents
└── docs/domain-architecture/       # Domain and architecture decisions, rules and counterexamples
```

The root project is a Maven aggregator. Regular builds include the first three modules.
`end-to-end-tests` is enabled only by the `e2e` profile so that ordinary module builds do not
unconditionally start the complete container topology.

## Architecture and Technology (`hexagonal/mybatis-plus`: Hexagonal)

- Java 25, Maven, Spring Boot and JFoundry (see `pom.xml` for dependency versions)
- MyBatis-Plus, PostgreSQL 17, Flyway
- Kafka, Redis/Redisson, Testcontainers
- JUnit 5, ArchUnit, Awaitility
- The command side uses the `ExpenseClaim` aggregate and explicit Command/Handler/Dispatcher types
- The claim lifecycle is a jfoundry state machine transition table; the reimbursement that follows
  final approval runs on the jfoundry workflow engine
- The query side uses view-oriented MyBatis queries and a payment-status projection without
  restoring aggregates
- CQRS does not use Event Sourcing; command tables and query projections remain in the same expense
  database

The expense service keeps Hexagonal roles explicit while organizing the application core by
business capability:

```text
expenseapproval
├── domain                    aggregate, value objects, Repository, state machine, domain policy
├── application
│   ├── claim/command         command handlers; port/in holds the primary command Ports and their commands
│   ├── claim/port            inbound item identifier (ItemId)
│   ├── claim/view            shared claim identifier (ClaimId)
│   ├── claim/query           query service; port/in, port/out, read models in view, failures in failure
│   ├── approval              approval path, monthly-limit guard and final-approval executor; port/out
│   ├── payment               payment-result projection; port/in for the Kafka listener, port/out
│   ├── reimbursement         reimbursement steps and operator access; port/in, port/out and view
│   └── identity/port         the acting user as the inbound contract names it
└── adapter
    ├── in                    HTTP, Kafka, and workflow Primary Adapters
    │   ├── web
    │   ├── messaging
    │   └── workflow          registers the task handlers the workflow engine calls
    └── out                   persistence and query Secondary Adapters
        ├── persistence
        ├── workflow          drives the reimbursement workflow on the engine
        └── reimbursement     writes the reimbursement record
```

`expenseapproval` is one jMolecules architectural unit, declared with
`@Hexagon(exposes = PRIMARY_PORTS)` in its `package-info.java`: code outside the unit may name only
its primary ports. The composition root, `io.huahill.jfoundry.demo.boot`, sits outside the unit. It
wires the adapters and the application services and is excluded from the unit boundary check only;
nothing in the unit may depend on it.

The application core is capability-first, with `port.in` and `port.out` nested only where directional
contracts are needed. `UseCase`, `Port`, and `Adapter` are used here because this branch explicitly
selects Hexagonal Architecture; they are not universal DDD naming rules. This branch selects the
`adapter.in/out` package convention; `adapter.primary/secondary` is an equivalent alternative, but
the two vocabularies must not be mixed in one project.

The inbound access policy is port-only: a driving adapter names the primary ports and the models
they expose, never an application service or a domain type. The contract owns its vocabulary —
`ClaimId`, `ItemId`, `ExpenseCategory`, `ApprovalActor` and the state in `ClaimViews` — and the
command handlers and services translate it into the domain types. `ClaimViews` belongs to the
neutral `application.claim.query.view` package because both inbound and outbound query contracts
use it. The same principle puts `ReimbursementRecord` and `PaymentOutcome` in
`application.reimbursement.view` and their shared claim identifier in `application.claim.view`.
The record port alone owns `ReimbursementEntry`, so it stays in `application.reimbursement.port.out`.

Each mechanism has a distinct responsibility:

- `ExpenseClaim` protects state transitions and approval rules for one expense claim.
- `ClaimTransitions` is the claim lifecycle as one transition table; the aggregate fires an event and
  applies the target state the table returns.
- MyBatis-Plus optimistic locking protects concurrent modification of one aggregate.
- A Redis lock serializes the cross-aggregate monthly limit check by employee and month.
- Creating a claim is idempotent. The request carries an `Idempotency-Key`, and jFoundry's
  `IdempotencyExecutor` answers a repeated key with the first claim instead of creating another.
- Transactional Outbox commits business changes and pending messages in the same database
  transaction.
- Inbox handles Kafka's at-least-once duplicate delivery by `eventId + consumerName`.
- Kafka carries only versioned integration events, not internal domain events.
- Payment results belong to the query projection. They do not enter the `ExpenseClaim` aggregate,
  and payment failure does not revoke approval.
- The workflow engine runs the reimbursement after final approval. The claim itself stops changing
  once it is approved.

## Complete Message Path

```text
HTTP command
  -> ExpenseClaim aggregate
  -> Expense PostgreSQL + approval Outbox
  -> Kafka: expense-approval.events.v1
  -> Payment Inbox + payment-result Outbox
  -> Kafka: payment.events.v1
  -> Expense Inbox + claim_payment_status projection
  -> signal for the claim's reimbursement workflow
  -> workflow: await-payment-result, then settle
  -> HTTP query returns PENDING / PAID / FAILED
```

The default business rules retain only the complexity required to validate the architecture. An
employee's monthly final-approval limit is `10,000.00 CNY`. A payment succeeds when its amount does
not exceed `8,000.00 CNY`; larger payments return a deterministic failure result.

## Claim Lifecycle and Reimbursement Workflow

Two jfoundry capabilities shape what happens to a claim, and they do not overlap. The state machine
owns the claim's own lifecycle. The workflow engine owns the cross-system process that starts with
final approval.

### State machine

`ClaimTransitions.LIFECYCLE` is one transition table for every state change of an `ExpenseClaim`.
The aggregate keeps its current state and fires an event together with the facts the guards need.
The table returns the target state or raises a domain failure that carries a stable code.

```java
public static final StateMachine<ClaimState, ClaimEvent, ClaimFacts> LIFECYCLE =
        StateMachineBuilder.<ClaimState, ClaimEvent, ClaimFacts>builder()
                .from(ClaimState.DRAFT).on(ClaimEvent.SUBMIT)
                        .when(CLAIMANT_ONLY, ACTED_BY_CLAIMANT)
                        .when(ITEM_REQUIRED, ClaimFacts::hasItems)
                        .to(ClaimState.PENDING_MANAGER)
                .from(ClaimState.PENDING_MANAGER).on(ClaimEvent.MANAGER_APPROVE)
                        .when(SELF_APPROVAL_FORBIDDEN, ACTED_BY_APPROVER)
                        .when(FINANCE_APPROVAL_REQUIRED, FINANCE_APPROVAL_NEEDED)
                        .to(ClaimState.PENDING_FINANCE)
                // The remaining edges follow the same shape.
                .build();

state = ClaimTransitions.LIFECYCLE.fire(state, event,
        new ClaimFacts(claimant.equals(actor), !items.isEmpty(), financeApprovalRequired));
```

An event without an edge for the current state raises a `DomainStateException` with the code
`statemachine.transition.undefined`. A rejected guard raises a `DomainRuleViolationException` that
carries the guard's own code. The codes are resolved to text at the HTTP boundary through
`messages.properties`, so the domain never composes caller-facing messages: a skipped approval stage
is a `409` and a self-approval is a `422`, both with a stable `code` in the problem body.

`ClaimTransitionsTest` shows the other side of the table: `reachableFrom` proves that every state is
reachable from `DRAFT`, `availableEvents` previews what an actor may do next, and
`StateMachineDiagram.mermaid` pins the declared edges.

### Reimbursement workflow

Final approval is the last change the claim itself goes through. Waiting for the payment processor
and settling the reimbursement is a process with an external wait, so it runs on the workflow engine
instead of becoming more claim state. The final approval transaction starts one `claim-reimbursement`
workflow in the same database transaction that approves the claim.

```text
await-payment-result   INDEPENDENT   reads the payment projection; a result that already arrived
                                    completes the step, otherwise the step ends in an asynchronous
                                    wait on the payment-processor
        |
        |             signal from the payment-result Inbox, or the wait's timeout
        v
settle                 LOCAL         writes the reimbursement record in the same transaction that
                                    completes the task
```

The engine stays behind ports, as any other technology does:

- `JfoundryReimbursementProcessAdapter` submits the definition and turns `start`, the payment-result
  signal, and the operator restart into engine calls. It implements `ReimbursementProcessPort`.
- `ReimbursementTaskHandlers` registers the two handlers by their codes and translates between the
  engine's `TaskContext`/`TaskResult` and the `ReimbursementTasks` primary port.
- `ReimbursementTaskService` is the business meaning of the two steps. It never talks to the engine,
  which also keeps the bean graph free of cycles: the engine needs its handlers while it is created.
- `MybatisReimbursementRecordAdapter` keeps the reimbursement record in `ReimbursementRecordPort`:
  the link between the claim and its workflow, and the settlement.

The payment result arrives through the Kafka Inbox. `PaymentResultProjector` projects it and signals
the waiting attempt in the same transaction, so a result is never projected without also continuing
the reimbursement.

The engine keeps no signal that arrives before a wait is armed: it answers `NOT_READY` while the
wait step runs and `STALE` while the step has not started. The demo handles that on both sides: a
step that starts after the result finds it in the projection itself, and a step that was running
while the result was committed gets the signal again once it has armed its wait.

When no result arrives within `expense-approval.reimbursement.payment-result-timeout`, the wait step
times out with an unknown outcome and the workflow fails. The engine does not replay an unknown
outcome without evidence, so an operator first confirms with the payment processor and then calls
`ReimbursementOperations.restartPaymentWait(claimId)`, which resumes the workflow with
`Recovery.CONFIRMED_NOT_EXECUTED`.

The workflow worker runs inside the expense service and is off by default, like the Outbox
dispatcher. The five engine tables come from the jfoundry PostgreSQL template and are installed by
`V3__workflow_and_reimbursement.sql`. The command idempotency record comes from the jfoundry
PostgreSQL template as well and is installed by `V4__idempotency.sql`.

## Prerequisites

- JDK 25
- Maven 3.9+; Maven 4.0.0-rc-7 is verified
- Docker; container tests start two PostgreSQL instances, Kafka, and Redis

jFoundry's command idempotency is not part of a release yet, so the root POM pins a snapshot of
`io.github.huahill:jfoundry-*` and declares Maven Central's snapshot repository. Move
`jfoundry.version` to the next release, and drop that repository, once it contains
`jfoundry-idempotency-core`.

Architecture annotations use native `org.jmolecules.architecture.*` packages, with the matching
jMolecules artifacts managed by the jfoundry BOM chain; the architecture rules come from
`jfoundry-test-support`. The claim query pages through `PaginationInnerInterceptor`, so
`expense-approval-service` declares `mybatis-plus-jsqlparser` explicitly: the jfoundry starters no
longer bring the pagination plugin, because their Outbox and Inbox stores use JDBC directly.

`HexagonalArchitectureTest` analyzes production classes only. It combines jFoundry's guards with the
unit-aware Hexagonal rules, enables jFoundry's unit-structure rules for the port-only inbound access
policy, and adds two project rules. Each rule that the project can break has a `…Fixture`
counterexample: the application core stays runtime neutral (no Spring, Jakarta, MyBatis-Plus,
Quarkus, or Helidon type in `application` or `domain`), the unit does not depend on the composition
root, driving adapters name only the inbound contract, shared views remain independent of both port directions,
and the inbound contract uses only contract packages within the unit. Every application-core
package declares `@Application`, and application services
take at most seven constructor parameters. `AGENTS.md` and `docs/domain-architecture/` record these
decisions.

## Tests and Acceptance

Run the regular module tests:

```bash
mvn test
```

Run acceptance tests that include the complete cross-application path:

```bash
mvn clean verify -Pe2e
```

The `e2e` profile uses Testcontainers to start two independent PostgreSQL instances, Kafka, Redis,
and two Spring Boot application contexts. It verifies six real scenarios:

1. Final approval results in successful payment, a `PAID` projection, and a settled reimbursement
   workflow.
2. An amount above the single-payment limit produces a `FAILED` projection and a reimbursement
   settled with the `FAILED` outcome.
3. Redelivery of the same approval event is processed only once by the payment Inbox.
4. When two claims for the same employee and month compete concurrently for the monthly limit, only
   one receives final approval.
5. Exceeding the monthly limit rolls back the aggregate state and does not write an approval Outbox
   record.
6. Creating a claim twice with the same `Idempotency-Key` returns the first claim, and reusing the
   key with a different title is rejected with `409`.

The module tests cover jfoundry's state machine, workflow engine and command idempotency separately
from the messaging path.
`ClaimTransitionsTest` and `ExpenseClaimTest` exercise the transition table through the aggregate.
`ReimbursementWorkflowIntegrationTest` runs the workflow against the engine with its worker off, so
that each case decides when a step runs: the normal wait and signal, a result that arrives before the
wait is armed, a failed payment, and a timeout that fails the workflow until an operator restarts it.
`ExpenseApprovalAcceptanceTest` adds the other side of command idempotency: when the creation is
rejected, its idempotency record rolls back with it, so the same key can be used again.

The demo does not repeat jfoundry's dispatcher retry, recovery, cleanup, and concurrent-claim tests.
It verifies that those framework capabilities compose correctly at real business boundaries.

### Native Image Acceptance

The regular `-Pe2e` run executes the JVM suite; its Native suite is conditional on both native
executables being present. Run the guarded Native path to build both applications and verify the
JVM and Native scenarios together:

```bash
scripts/native-acceptance.sh -o
```

This requires GraalVM 25 with `native-image`, the platform C toolchain, Docker, and cached Maven
dependencies when using `-o`. The script checks both executables and requires the Native test report
to contain executed tests with no skips. Missing images or skipped Native tests fail the command.

When both images have already been built from this checkout, run only the verification phase:

```bash
scripts/native-acceptance.sh --test-only -o
```

The native build enables HTTPS URL support required by Flyway during startup.

Preserve build outputs between compilation and verification: `clean` removes the native executables.

## Local Run

Local execution expects the following services:

- Expense PostgreSQL: `localhost:5432/expense_approval`
- Payment PostgreSQL: `localhost:5432/payment_simulator`
- Kafka: `localhost:9092`
- Redis: `localhost:6379`

At startup, each application executes the Flyway migrations under its module's
`src/main/resources/db/migration/` directory. The following environment variables override the
default connections:

| Environment variable | Default |
|---|---|
| `EXPENSE_APPROVAL_DB_URL` | `jdbc:postgresql://localhost:5432/expense_approval` |
| `EXPENSE_APPROVAL_DB_USERNAME` / `EXPENSE_APPROVAL_DB_PASSWORD` | `expense_approval` |
| `PAYMENT_SIMULATOR_DB_URL` | `jdbc:postgresql://localhost:5432/payment_simulator` |
| `PAYMENT_SIMULATOR_DB_USERNAME` / `PAYMENT_SIMULATOR_DB_PASSWORD` | `payment_simulator` |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` |
| `EXPENSE_APPROVAL_REDIS_HOST` / `EXPENSE_APPROVAL_REDIS_PORT` | `localhost` / `6379` |

The default configuration disables Kafka listeners, the Outbox dispatcher, and the workflow worker
so that starting one application does not produce useless background retries. Enable them explicitly
for complete local integration:

```bash
export JFOUNDRY_OUTBOX_DISPATCHER_ENABLED=true
export JFOUNDRY_WORKFLOW_WORKER_ENABLED=true
export EXPENSE_APPROVAL_KAFKA_LISTENER_ENABLED=true
export PAYMENT_SIMULATOR_KAFKA_LISTENER_ENABLED=true

mvn -pl payment-processor-simulator spring-boot:run
```

Start the expense service in another terminal:

```bash
mvn -pl expense-approval-service spring-boot:run
```

Without the workflow worker, the reimbursement of an approved claim stays in its initial state until
a worker runs; nothing is lost. `EXPENSE_APPROVAL_PAYMENT_RESULT_TIMEOUT` overrides how long the
workflow waits for a payment result before it fails and needs an operator (default `PT1H`).

The expense service listens on port `8080` by default:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

The payment simulator is a Kafka-driven non-web application and does not expose an HTTP port.

## Business API

Every expense request uses two simplified identity headers:

```text
X-User-Id: employee-1
X-User-Role: EMPLOYEE
```

The available roles are `EMPLOYEE`, `MANAGER`, and `FINANCE`. The main workflow lets an employee
create a draft, maintain expense items, and submit the claim. Manager approval immediately grants
final approval to a low-value claim; a high-value claim continues to finance approval. Final
approval checks the monthly limit and starts payment asynchronously. Nobody can approve their own
claim.

`POST /api/claims` requires an `Idempotency-Key` header of at most 128 characters. The client
generates one key per creation intent and reuses it when it retries that request. The same key
with the same title answers `201` with the first claim's `Location`; the same key with a
different title answers `409` with the problem code `idempotency.key-conflict`.

Example request to create an expense claim:

```bash
curl --fail-with-body -i -X POST http://localhost:8080/api/claims \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: employee-1' \
  -H 'X-User-Role: EMPLOYEE' \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{"title":"Customer visit"}'
```

When claim details are queried, the payment status eventually converges from `PENDING` to `PAID`
or `FAILED`.

---

## Validation Conclusions and Capability Boundaries

### Current Branch Assessment

Within the selected Java 25, Spring Boot, MyBatis-Plus, PostgreSQL, Kafka, and Redis stack, this demo
currently uses Hexagonal Architecture on `hexagonal/mybatis-plus`. This branch proves that the `domain-architecture`
plugin and optional jfoundry support can guide an AI agent from business requirements and domain
modeling through a Hexagonal architecture decision, domain implementation, a state machine for the
claim lifecycle, a workflow engine for the reimbursement after approval, CQRS, command
idempotency, Outbox, Inbox, distributed locking, persistence, and end-to-end acceptance.

### Cross-Variant Validation

The separately maintained `onion/mybatis-plus` branch applies Onion Simple Architecture to the same
application without changing its business rules, database model, integration contracts, or
acceptance scenarios, and `hexagonal/jpa` keeps this Hexagonal structure with JPA instead of
MyBatis-Plus. Together, the three branches validate two alternative architecture decisions and
two persistence technologies; no branch mixes the two styles.

This conclusion does not come from the scaffold structure. It comes from a real business path: HTTP
commands enter an aggregate; a repeated create request is answered with its first claim; business
data and Outbox records commit in one transaction; Kafka delivers across processes; both
consumers use Inbox for idempotency; payment results reach a query projection; and Redis locking
plus a database transaction protects the cross-aggregate monthly limit.

### Cross-Variant Validation Evidence

- jfoundry uses Java 25 as its release baseline and passed its Java 25 CI test matrix.
- Every plugin skill, the Codex plugin manifest, and the Claude marketplace metadata passed
  validation.
- All three branches passed their complete automated suites, and each runs all six
  container-based end-to-end scenarios.
- Onion validation covers explicit Domain, Application, and Infrastructure rings, inward dependency
  rules, DDD repository conventions, and the existing targeted CQRS structure.
- End-to-end coverage includes payment success, payment failure, duplicate delivery, concurrent
  monthly-limit enforcement, over-limit rollback without an Outbox record, and the idempotent
  creation of a claim.
- A separately started local environment also completed the entire path from HTTP approval to a
  `PAID` payment projection through real middleware.

### Corrections in the Demo

The demo evolved from a single-module expense approval project into a four-module project while
keeping business logic deliberately simple. CQRS did not become a generic command bus, and the
payment simulator was not forced into a DDD aggregate. Every mechanism has one real and necessary
responsibility.

The project also corrected package-level Port annotations on mixed packages, the absence of an
independent Maven profile for E2E tests, and fixed sleeps. Kafka listeners and the Outbox dispatcher
are now disabled for ordinary local startup and explicitly enabled in the complete integration
environment. The application core is now grouped by claim, approval, payment, and identity rather
than by global `command`, `service`, `integration`, and `port` buckets; direction-specific Port
packages now live below their owning capabilities. Domain policy moved into the domain, while
Hexagonal Primary/Secondary Port and Adapter roles remain explicit at type level.

The same business implementation was then migrated to Onion rings without changing acceptance
behavior: web and messaging moved to infrastructure, application dependencies received
responsibility-first names, and the domain Repository remained an inner-ring DDD contract.

### Capability Boundaries

The current evidence confirms that, within the validated stack and business complexity, jfoundry
and the `domain-architecture` plugin are sufficient for an AI agent to develop a complete business
project using DDD, either of the separately validated Hexagonal or Onion Simple architecture styles, and
reliable messaging. The styles remain separate architecture choices rather than one combined model.

The Onion validation uses package-level rings inside one Maven application module. It validates
ArchUnit dependency rules, but not compile-time isolation between separately built ring modules.
This conclusion also cannot be generalized directly to non-Spring runtimes, other ORMs, or other
message brokers. Security, observability, deployment, capacity, and production operations are
outside this demo's validation scope. The Spring 7 composed-annotation
attribute-mapping issue is tracked by the open jMolecules
[issue #153](https://github.com/xmolecules/jmolecules/issues/153) and should not be worked around by
adding Spring `@AliasFor` to jfoundry's runtime-neutral modules. The BeanPostProcessor early
initialization issue exposed by the demo came from jfoundry Spring AOP auto-configuration rather
than `jmolecules-jackson`; jfoundry now uses Spring's canonical auto-proxy creator and lazily
resolves advisor interceptors. Further validation should prioritize a genuinely different runtime
or infrastructure implementation instead of adding more expense-approval business complexity.
