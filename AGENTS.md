# Repository Guide

These notes are for coding agents. Setup and usage for people stay in `README.md`, `README_ZH.md`
and `docs/`.

This repository is the expense approval demo of [jFoundry](https://github.com/huahill/jfoundry): a
claim goes from submission to final approval and then through a reimbursement that waits for a
payment processor. It shows that an agent can build a complete architecture path with the
[domain-architecture](https://github.com/huahill/domain-architecture-skills) plugin and jFoundry.
Dependency versions come from `pom.xml`; do not copy them into this file.

## Branches

One repository, three long-lived line branches, each a complete variant:

| Branch | Architecture | Persistence |
|---|---|---|
| `hexagonal/mybatis-plus` (default) | Hexagonal | MyBatis-Plus |
| `hexagonal/jpa` | Hexagonal | JPA |
| `onion/mybatis-plus` | Onion Simple | MyBatis-Plus |

This file describes the branch it is committed on: `hexagonal/mybatis-plus`. Commit directly on the
line branch and push with a fast-forward. These demos use no pull requests and no merge commits.

## Layout

- `expense-approval-service/` is the business service. Its Java root is `io.huahill.jfoundry.demo`.
  - `expenseapproval` is the one business unit, declared with `@Hexagon(exposes = PRIMARY_PORTS)` in
    its `package-info.java`: `domain`, `application` (organized by capability), `adapter.in` and
    `adapter.out`.
  - `boot` is the composition root: the Spring Boot application, the bean wiring in
    `boot.config.ApplicationConfiguration`, and the MyBatis and OpenAPI configuration. It sits
    outside the unit on purpose: the unit boundary rule lets outside code name the unit's exposed
    contract only, and wiring needs the implementations. Put no business rule, SQL or task handler
    here.
- `integration-contracts/` holds the versioned Kafka contracts (`ExpenseClaimApprovedV1`,
  `ReimbursementPaidV1`, `ReimbursementPaymentFailedV1`).
- `payment-processor-simulator/` stands in for the payment processor. It is MyBatis-Plus on every
  branch.
- `end-to-end-tests/` runs the complete message path; the module is only built with the `e2e`
  profile.
- `docs/domain-architecture/` holds the domain and architecture decisions; see "Decisions".
- `scripts/` holds `acceptance.sh` (HTTP acceptance against a running service) and
  `native-acceptance.sh`.

## Rules the Tests Enforce

`HexagonalArchitectureTest` analyzes production classes of `expenseapproval` and `boot` only.

- jFoundry guards and conventions run over the whole scope
  (`JFoundryRules.hexagonalStrictGuards()`).
- Role rules run over the whole scope, and the unit boundary rule runs with the composition root
  excluded (`JFoundryRules.hexagonal(options)`): outside code may name the unit's primary ports
  only.
- The structure of the unit (`JFoundryRules.hexagonalUnitStructure`): driving adapters depend on the
  unit through its inbound contract only, the contract uses only contract packages within the unit,
  shared views are independent of both port directions, and every application-core package declares
  `@Application`. Application services take at most seven constructor parameters. Nothing in the unit
  depends on `boot`.
- Project rules: the application core stays runtime neutral (no Spring, Jakarta, MyBatis-Plus,
  Quarkus or Helidon type in `application` and `domain`), the unit never depends on `boot`, and each
  adapter sits in its `adapter.in` or `adapter.out` package.
- Every project rule has a `…Fixture` counterexample in the test tree and a test that feeds it to
  the rule. Add one when you add a rule, and prove once that disabling the rule makes that test
  fail.
- A `…Fixture` class is never part of the analysis. Keep fixtures free of Spring stereotypes: the
  component scan also sees test classes.
- jMolecules evaluates unit boundaries only between the classes a rule is given. A counterexample
  for a unit rule is therefore checked together with the unit's production classes.

When adding code:

- A new use case is a primary port (`@PrimaryPort`, an interface in `port.in`) with its command
  record in the same package and its handler in the capability package. Wire the handler as a
  `@Bean` in `ApplicationConfiguration`; the application core carries no Spring annotation.
- A driving adapter names the inbound contract only: the ports, their commands, `ClaimId`, `ItemId`,
  `ExpenseCategory`, `ApprovalActor`, the read models and the failure types. When an adapter needs a
  new concept, add it to the contract and translate it into the domain type in the handler. Never
  pass a domain type through a port.
- Every package that holds application-core code needs a `package-info.java` with `@Application`.
  Keep application services at seven constructor parameters or fewer, and split them by
  responsibility rather than with a parameter object.
- A command that creates something takes an idempotency key. The caller supplies it (the web adapter
  reads the `Idempotency-Key` header), and the handler runs the creation through
  `IdempotencyExecutor.executeLocal`: a retry answers with the first result, and the idempotency
  record commits or rolls back with the business write.
- A new outbound need is a secondary port (`@SecondaryPort`) in `port.out`, with its adapter in the
  matching `adapter.out` package. A model that an inbound and an outbound port share lives in the
  capability's `view` package, including shared field types. Keep the port annotation on the
  interface. Also annotate a homogeneous `port.out` package to cover its port-specific records.
- Runtime types (Spring, Jakarta, MyBatis-Plus, Kafka, Redisson, the workflow engine) belong in
  adapters or in `boot`. jFoundry contracts such as `TransactionRunner`, `LockExecutor`,
  `IdempotencyExecutor` and `InboxTemplate` are runtime neutral.
- SQL is a Flyway migration in `expense-approval-service/src/main/resources/db/migration`. The
  Outbox, Inbox, workflow and idempotency tables are copied from jFoundry's templates, as `V2`, `V3`
  and `V4` do.
- A new Spring bean needs its native image hints; `NativeBindingHintsTest` and the native acceptance
  cover them.

## Commands

```bash
mvn -pl expense-approval-service -am test   # unit, integration and architecture tests of the service
mvn clean verify -Pe2e                      # the complete JVM path, including the end-to-end module
scripts/native-acceptance.sh -o             # Native Image build and native end-to-end acceptance
```

`mvn test` without `-pl` runs every module except `end-to-end-tests`. Maven resolves the
framework version declared in the root POM; while that version is a snapshot, it comes from the
Central snapshot repository the root POM declares.

The native build leaves AOT output in `target/classes`: class files named `*$$SpringCGLIB$$*`,
`*__Bean*` and `*__ApplicationContextInitializer*`. The architecture test ignores them, but run
`clean` before packaging for a JVM deployment.

## Style

- Java 25, four-space indentation, `///` documentation comments, English comments.
- `README.md` and this file are English; `README_ZH.md` is Chinese prose with English identifiers.
  Update both READMEs together.
- Use records for immutable value objects.

## Tests

JUnit 5, AssertJ, Awaitility and Testcontainers (PostgreSQL, Kafka, Redis). Test classes end with
`Test`; architecture counterexamples end with `Fixture`. Shared test support lives in
`expenseapproval.support`. An occasional `405` on the first request of a `RANDOM_PORT` test is a
port collision with a local IDE, not a regression; rerun.

## Decisions

`docs/domain-architecture/` is the decision memory of this branch, produced with the
`domain-architecture` plugin:

- `handoff.json` is the canonical handoff; `handoff.md` is rendered from it, never edited by hand.
  `revisions/` holds the handoffs that a later revision replaced.
- `01-domain-modeling.md` holds the business meaning, `03-architecture-guidance.md` the architecture
  rules with their counterexamples, and `04-jfoundry-implementation-guidance.md` the jFoundry
  landing.

They record choices, not tutorials, and they do not replace the architecture skills. Rerun
`domain-modeling` when a change touches business meaning, `domain-architecture-guidance` when it
touches boundaries or rules, and `using-jfoundry` for any Java change.

## Commits

Conventional Commits with an English subject and body, for example `test(architecture): ...` or
`refactor(demo): ...`. No `Co-Authored-By` or other tool trailers.
