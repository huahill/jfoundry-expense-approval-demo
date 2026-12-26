# JFoundry Implementation Guidance

How the decisions above land on jFoundry. This file names the choices; it copies no coordinates,
versions or tutorials. Implementation resolves them again from the project build and from the
`using-jfoundry` skill.

## JFoundry Landing

- **Java version**: 25.
- **Version source**: the root `pom.xml` (`jfoundry.version` and the jFoundry BOM it imports).
- **Selected capabilities**: domain (aggregate, value objects, domain events), state machine
  (`ClaimTransitions.LIFECYCLE`), workflow engine (the `claim-reimbursement` definition with its
  JDBC store), transaction abstraction (`TransactionRunner`), command idempotency
  (`IdempotencyExecutor` on the JDBC store) for claim creation, Outbox, Inbox, distributed lock
  (`LockExecutor` on Redis), persistence through MyBatis-Plus data types and mappers.
- **Runtime choice**: Spring Boot with WebMVC, JDBC, Kafka and Redis; Flyway migrations owned by the
  application.
- **Application runtime integration policy**: application code uses only runtime-neutral jFoundry
  contracts. Spring, Jakarta, persistence, broker, cache and workflow engine types stay in the
  adapters and in the composition root `boot`, which owns all configuration. Domain code has no
  runtime or technology API.
- **Project and Maven module shape**: `integration-contracts`, `expense-approval-service`,
  `payment-processor-simulator`, and `end-to-end-tests` behind the `e2e` profile. Only
  `expense-approval-service` changes between the line branches.
- **Primary architecture style**: Hexagonal Architecture; one `@Hexagon` unit that exposes primary
  ports.
- **Package roles and dependency direction**: as recorded in `03-architecture-guidance.md`; the
  architecture test enforces it.
- **Architecture annotations**: native `org.jmolecules.architecture.*` and `org.jmolecules.ddd.*`
  annotations, with no aliases of this project's own; the rules come from `jfoundry-test-support`.
- **Port ownership**: each application capability owns its ports in `port.in` and `port.out`;
  driving adapters implement or call the primary ports, driven adapters implement the secondary
  ports. The inbound contract owns its vocabulary (`ClaimId`, `ItemId`, `ExpenseCategory`,
  `ApprovalActor` and the read models); a driving adapter never names a domain type.
- **Aggregate repository and read-side contracts**: `ExpenseClaimRepository` is the domain
  repository. The query side reads through `ExpenseClaimViewPort` and `PaymentStatusProjectionPort`;
  projections are never turned back into aggregates.
- **Persistence mapping**: `ExpenseClaim`: a business persistence adapter
  (`MybatisExpenseClaimRepository`) over MyBatis-Plus data types and mappers (`ExpenseClaimData`,
  `ExpenseItemData`, `ClaimActionData`) that keeps root and dependents consistent in one save and
  relies on optimistic locking. Read models and the reimbursement record use their own MyBatis-Plus
  mappers.
- **Exception handling**: domain failures carry stable codes (`DomainStateException`,
  `DomainRuleViolationException`). The web adapter turns them into problem bodies through
  `messages.properties`; it never composes caller-facing text in the core.
- **Outbox, Inbox, lock and broker**: Outbox carries the integration events of the claim and of the
  reimbursement; Inbox deduplicates payment results by event id and consumer name; a Redis lock
  serializes the monthly limit check per employee and month; Kafka carries versioned integration
  events only. The Outbox dispatcher and the workflow worker are off by default and enabled by
  configuration.
- **Command idempotency**: creating a claim runs through `IdempotencyExecutor.executeLocal`. The
  caller's `Idempotency-Key` identifies the creation intent, a fingerprint of the command rejects
  the same key with different input, and a rejected creation rolls its idempotency record back
  together with the business write. Commands on an existing claim stay plain: the aggregate's state
  transitions already reject a repeated submit or approval.
- **Workflow engine access**: the engine sits behind the `ReimbursementProcessPort` and
  `ReimbursementTasks` primary port. Reads of a workflow instance go through the adapter's own
  transaction with bounded retries, because `WorkflowEngine.find` is an unlocked multi-statement
  read and retrying it inside the Inbox transaction marks that transaction rollback-only. The
  adapter signals again after commit when the engine answered `STALE` for a wait that has not
  started yet.
- **SQL**: application tables are Flyway migrations; the Outbox, Inbox, workflow and idempotency
  tables are copied from jFoundry's templates into those migrations.
- **Verification commands**:
  - `mvn -pl expense-approval-service -am test`: unit, integration and architecture tests.
  - `mvn clean verify -Pe2e`: the complete JVM path.
  - `scripts/native-acceptance.sh -o`: Native Image build and native end-to-end acceptance.
- **Readiness for implementation planning**: ready; the demo is implemented and verified. Later
  changes start from the open questions in `03-architecture-guidance.md`.
