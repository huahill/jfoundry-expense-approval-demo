# Team Expense Approval Demo

English | [中文](README_ZH.md)

> **Current branch:** this README and the checked-out `onion-architecture` branch describe the
> Onion Simple Architecture implementation. The Hexagonal implementation is maintained separately
> on [`hexagonal/mybatis-plus`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/hexagonal/mybatis-plus).

This is a business-light demo with a complete architecture path. It validates whether an AI agent
can use the `domain-architecture` plugin and optional jfoundry support to move from complete
requirements through domain modeling, architecture decisions, implementation, and automated
acceptance. The project deliberately avoids expanding organization structures, approval matrices,
and other complex business concerns. On the current `onion/mybatis-plus` branch, its focus is to
verify that DDD, Onion Simple Architecture, CQRS, Outbox, Inbox, Kafka, distributed locking, and
persistence can be combined correctly. The separate `hexagonal/mybatis-plus` branch reuses the same business and
acceptance baseline to validate Hexagonal Architecture without changing this branch's architecture.

This project explicitly uses jfoundry to validate the plugin's `using-jfoundry`
landing phase. **jfoundry is not required by the `domain-architecture` plugin.** Projects that do
not use jfoundry can still use the domain modeling and architecture guidance capabilities
independently.

## Architecture Variants

| Branch | Architecture style | Status in this README |
|--------|--------------------|-----------------------|
| `onion/mybatis-plus` | Onion Simple Architecture | Current implementation; package structure and dependency descriptions below refer to this branch. |
| [`hexagonal/mybatis-plus`](https://github.com/huahill/jfoundry-expense-approval-demo/tree/main) | Hexagonal Architecture | Separately maintained default-branch variant with its own README and architecture vocabulary. |

Unless a section explicitly says "cross-variant" or names `main`, ring, package, naming, and
dependency descriptions in this README refer to the current Onion Simple branch.

## Project Structure

```text
jfoundry-expense-approval-demo/
├── integration-contracts/          # Versioned cross-process contracts; no shared domain model
├── expense-approval-service/       # Expense approval service using DDD and Onion Simple Architecture
├── payment-processor-simulator/    # External payment simulator with deliberately simple business logic
└── end-to-end-tests/               # Complete path through both applications and real middleware
```

The root project is a Maven aggregator. Regular builds include the first three modules.
`end-to-end-tests` is enabled only by the `e2e` profile so that ordinary module builds do not
unconditionally start the complete container topology.

## Architecture and Technology (`onion-architecture`: Onion Simple)

- Java 25, Maven, Spring Boot 4.1.2, jfoundry 2.0.0-SNAPSHOT
- MyBatis-Plus, PostgreSQL 17, Flyway
- Kafka, Redis/Redisson, Testcontainers
- JUnit 5, ArchUnit, Awaitility
- The command side uses the `ExpenseClaim` aggregate and explicit Command/Handler/Dispatcher types
- The query side uses view-oriented MyBatis queries and a payment-status projection without
  restoring aggregates
- CQRS does not use Event Sourcing; command tables and query projections remain in the same expense
  database

The expense service expresses Onion rings through packages and jfoundry annotations:

```text
expenseapproval
├── domain              @DomainRing: model and aggregate Repository contract
├── application         @ApplicationRing: claim, approval, payment, and identity capabilities
├── infrastructure      @InfrastructureRing: web, messaging, persistence, and query implementations
└── boot                composition root and runtime wiring; not a business ring
```

Dependencies point inward from infrastructure to application to domain. CQRS, Repository, Outbox,
Inbox, and distributed locking retain responsibilities independent of the selected primary
architecture style.

The package and type names are DDD-first. `application.claim.command/query` groups CQRS roles below
the expense-claim capability, while approval and payment coordination have their own capability
packages. Onion Architecture does not define Port or Adapter roles. This demo uses
`ExpenseClaimViewReader`, `ApprovedExpenseAmountReader`, and `PaymentStatusProjectionStore` because
`Reader` and `Store` state the contracts' actual Java responsibilities. Those suffixes are a local
project convention, not official DDD or Onion patterns and not a jfoundry requirement. Names such as
`MybatisExpenseClaimViewReader` add technology only in infrastructure implementations.

Those persistence Readers and Stores extend jfoundry's `AbstractPersistenceAdapter`: their contract
methods explicitly use `query` or `modify`, while Spring runtime integration supplies technical
failure translation without a translator constructor dependency or local try/catch block.

Each mechanism has a distinct responsibility:

- `ExpenseClaim` protects state transitions and approval rules for one expense claim.
- MyBatis-Plus optimistic locking protects concurrent modification of one aggregate.
- A Redis lock serializes the cross-aggregate monthly limit check by employee and month.
- Transactional Outbox commits business changes and pending messages in the same database
  transaction.
- Inbox handles Kafka's at-least-once duplicate delivery by `eventId + consumerName`.
- Kafka carries only versioned integration events, not internal domain events.
- Payment results belong to the query projection. They do not enter the `ExpenseClaim` aggregate,
  and payment failure does not revoke approval.

## Complete Message Path

```text
HTTP command
  -> ExpenseClaim aggregate
  -> Expense PostgreSQL + approval Outbox
  -> Kafka: expense-approval.events.v1
  -> Payment Inbox + payment-result Outbox
  -> Kafka: payment.events.v1
  -> Expense Inbox + claim_payment_status projection
  -> HTTP query returns PENDING / PAID / FAILED
```

The default business rules retain only the complexity required to validate the architecture. An
employee's monthly final-approval limit is `10,000.00 CNY`. A payment succeeds when its amount does
not exceed `8,000.00 CNY`; larger payments return a deterministic failure result.

## Prerequisites

- JDK 25
- Maven 3.9+; Maven 4.0.0-rc-7 is verified
- Docker; container tests start two PostgreSQL instances, Kafka, and Redis

The demo targets `io.github.huahill:jfoundry-*` at `2.0.0-SNAPSHOT`. This migration uses a local
jfoundry checkout for verification; it is not release-candidate acceptance or a stable-release claim.
Architecture annotations use native `org.jmolecules.architecture.*` packages, with the matching
jMolecules artifacts managed by the jfoundry BOM chain; the architecture rules come from
`jfoundry-test-support`. The claim query pages through `PaginationInnerInterceptor`, so
`expense-approval-service` declares `mybatis-plus-jsqlparser` explicitly: the jfoundry starters no
longer bring the pagination plugin, because their Outbox and Inbox stores use JDBC directly.

Install the local jfoundry checkout before building the demo:

```bash
cd /Users/huangxiao/Workspace/mine/jfoundry
./mvnw clean install -DskipTests
```

For repeatable local-checkout verification after other dependencies are cached, use Maven's `-o`
flag so a remote snapshot cannot replace the local installation.

## Tests and Acceptance

Run the regular module tests:

```bash
cd /Users/huangxiao/Workspace/mine/jfoundry-expense-approval-demo
mvn test
```

Run acceptance tests that include the complete cross-application path:

```bash
mvn clean verify -Pe2e
```

The `e2e` profile uses Testcontainers to start two independent PostgreSQL instances, Kafka, Redis,
and two Spring Boot application contexts. It verifies five real scenarios:

1. Final approval results in successful payment and a `PAID` projection.
2. An amount above the single-payment limit produces a `FAILED` projection.
3. Redelivery of the same approval event is processed only once by the payment Inbox.
4. When two claims for the same employee and month compete concurrently for the monthly limit, only
   one receives final approval.
5. Exceeding the monthly limit rolls back the aggregate state and does not write an approval Outbox
   record.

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
Native verification against a local snapshot remains separate from acceptance of a published,
immutable release candidate.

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

The default configuration disables Kafka listeners and the Outbox dispatcher so that starting one
application does not produce useless background retries. Enable them explicitly for complete local
integration:

```bash
export JFOUNDRY_OUTBOX_DISPATCHER_ENABLED=true
export EXPENSE_APPROVAL_KAFKA_LISTENER_ENABLED=true
export PAYMENT_SIMULATOR_KAFKA_LISTENER_ENABLED=true

mvn -pl payment-processor-simulator spring-boot:run
```

Start the expense service in another terminal:

```bash
mvn -pl expense-approval-service spring-boot:run
```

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

Example request to create an expense claim:

```bash
curl --fail-with-body -i -X POST http://localhost:8080/api/claims \
  -H 'Content-Type: application/json' \
  -H 'X-User-Id: employee-1' \
  -H 'X-User-Role: EMPLOYEE' \
  -d '{"title":"Customer visit"}'
```

When claim details are queried, the payment status eventually converges from `PENDING` to `PAID`
or `FAILED`.

---

## Validation Conclusions and Capability Boundaries

### Current Branch Assessment

Within the selected Java 25, Spring Boot, MyBatis-Plus, PostgreSQL, Kafka, and Redis stack, this demo
currently uses Onion Simple Architecture on `onion-architecture`. This branch proves that the
`domain-architecture` plugin and optional jfoundry support can guide an AI agent from business
requirements and domain modeling through an Onion architecture decision, domain implementation,
CQRS, Outbox, Inbox, distributed locking, persistence, and end-to-end acceptance.

### Cross-Variant Validation

The separately maintained `main` branch applies Hexagonal Architecture to the same application
without changing its business rules, database model, integration contracts, or acceptance
scenarios. Together, the two branches validate two alternative architecture decisions; they are
not two architecture styles active in the current `onion-architecture` codebase.

This conclusion does not come from the scaffold structure. It comes from a real business path: HTTP
commands enter an aggregate; business data and Outbox records commit in one transaction; Kafka
delivers across processes; both consumers use Inbox for idempotency; payment results reach a query
projection; and Redis locking plus a database transaction protects the cross-aggregate monthly
limit.

### Cross-Variant Validation Evidence

- jfoundry uses Java 25 as its release baseline and passed its Java 25 CI test matrix.
- Every plugin skill, the Codex plugin manifest, and the Claude marketplace metadata passed
  validation.
- Both architecture variants passed the same complete automated suite, including all five
  container-based end-to-end scenarios.
- Onion validation covers explicit Domain, Application, and Infrastructure rings, inward dependency
  rules, DDD repository conventions, and the existing CQRS structure.
- End-to-end coverage includes payment success, payment failure, duplicate delivery, concurrent
  monthly-limit enforcement, and over-limit rollback without an Outbox record.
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
environment. The same business implementation was then migrated from Hexagonal roles to Onion
rings: web and messaging moved to infrastructure, application dependencies received
responsibility-first names, and the domain Repository remained an inner-ring DDD contract.

### Remaining Technical Scope

The Spring 7 composed-annotation attribute-mapping issue is tracked by the open jMolecules
[issue #153](https://github.com/xmolecules/jmolecules/issues/153) and should not be worked around by
adding Spring `@AliasFor` to jfoundry's runtime-neutral modules. The BeanPostProcessor early
initialization issue exposed by the demo came from jfoundry Spring AOP auto-configuration rather
than `jmolecules-jackson`; jfoundry now uses Spring's canonical auto-proxy creator and lazily
resolves advisor interceptors. Further validation should prioritize a genuinely different runtime
or infrastructure implementation rather than adding more expense-approval business complexity.

### Capability Boundaries

The current evidence confirms that, within the validated stack and business complexity, jfoundry
and the `domain-architecture` plugin are sufficient for an AI agent to develop a complete business
project using DDD, either of the separately validated Hexagonal or Onion Simple architecture styles,
and reliable messaging. This does not mean the two styles are interchangeable or that either should
be selected without an architecture decision.

The current branch remains Onion Simple; the Hexagonal conclusion comes from the separately
maintained `main` branch.

The Onion validation uses package-level rings inside one Maven application module. It therefore
validates dependency rules through ArchUnit, but not compile-time isolation between separate ring
modules. The conclusion also cannot be generalized directly to non-Spring runtimes, other ORMs, or
other message brokers. Security, observability, deployment, capacity, and production operations are
outside this demo's validation scope.
