# Architecture Guidance

Decisions and validation rules of the `hexagonal/mybatis-plus` branch. Business meaning is in
[01-domain-modeling.md](01-domain-modeling.md); the jFoundry landing is in
[04-jfoundry-implementation-guidance.md](04-jfoundry-implementation-guidance.md).

## Selected Style

Hexagonal Architecture (Ports and Adapters) with native jMolecules annotations, organized by
business capability. The command side uses an aggregate with explicit command and handler types; the
query side reads views and projections. CQRS is used without Event Sourcing.

There is one architectural unit, `expenseapproval`, declared with `@Hexagon(exposes =
PRIMARY_PORTS)`. It contains the application core and all of its adapters.

Rejected: Onion Simple, which the `onion/mybatis-plus` branch validates separately; layer naming
(`layer`, `service`) as the only structure, which would not keep runtime types out of the core.

## Inbound Contract

The inbound contract is what a driving adapter may name inside the unit. It owns its vocabulary, so
a driving adapter never needs a domain type:

- `application.claim.command.port.in`: one `*UseCase` port per command with its `*Command` record
  next to it, and `ExpenseCategory` as the contract spells it.
- `application.claim.port.in` owns `ItemId`. The claim and reimbursement ports share `ClaimId` in
  `application.claim.view` because the outbound workflow adapter also builds a `ReimbursementRecord`
  with that identifier. Shared views keep their field types independent of both port directions.
- `application.identity.port.in`: `ApprovalActor` and `ApprovalRole`, the actor every inbound
  contract names, with the user id as a string.
- `application.claim.query`: the query port in `port.in`, its read models in `view` with their own
  `ClaimViews.ClaimState`, and `ClaimAccessDeniedException` in `failure`.
- `application.reimbursement`: the task and operator ports in `port.in` together with
  `ReimbursementWait` and `ReimbursementPlan`; `ReimbursementRecord` and `PaymentOutcome` are shared
  with the outbound ports and live in the neutral `view` package.
- `application.payment.port.in`: `PaymentResultUseCase`, the port the Kafka listener enters through.

The command handlers and the query and reimbursement services translate the contract vocabulary into
the domain vocabulary (`ExpenseClaimId`, `ExpenseItemId`, `UserId`, `ClaimState` and the domain
`ExpenseCategory`). Web request and response types stay adapter-local.

## Dependency Direction

- `domain` depends on nothing but the JDK and jFoundry's domain contracts.
- `application` depends on `domain` and on jFoundry's runtime-neutral contracts. The inbound
  contract depends on no application-core package.
- `adapter.in` depends on the unit through the inbound contract only.
- `adapter.out` implements the secondary ports and owns persistence, broker, cache and workflow
  engine types.
- Code outside the unit, today only the composition root `io.huahill.jfoundry.demo.boot`, may name
  the unit's primary ports only. Nothing in the unit depends on `boot`.

## Responsibility Boundaries

- **Inbound access policy: port-only.** A driving adapter names a primary port and its contract
  models; it does not name an application service, a domain type or a secondary port. Every kind of
  driving adapter follows it: the REST controller, the Kafka listener and the workflow task
  handlers.
- **Contract vocabulary**: the inbound contract defines the ids, the enums and the actor its ports
  use. Translation into domain types happens in the handlers and services of the application core.
- **Outbound ownership**: each capability owns its secondary ports in `port.out`; the adapter that
  fulfils a port lives in the matching `adapter.out` package.
- **Final approval**: `FinalApprovalCoordinator` decides how far an approval carries a claim,
  `MonthlyLimitGuard` runs the final approval under the claimant's monthly-limit lock and in one
  transaction, and `FinalApprovalExecutor` reads the claim again, checks the limit, approves, saves
  and starts the reimbursement.
- **Composition root**: `boot` constructs beans and holds the runtime configuration. It holds no
  business rule, SQL or task handler. It is excluded from the unit boundary check because wiring has
  to name the implementations; the role rules still verify any role it declares.
- **Unit policy**: one unit, no cross-unit callers. A second unit would need its own declaration and
  an entry in the test that asserts the declared units.
- **Role declarations**: every application-core package declares `@Application` in its
  `package-info`; ports and adapters carry their role on the type. A role declared on a package does
  not reach its sub-packages, so each package declares its own. The reimbursement `port.out` package
  also declares `@SecondaryPort`, so that `ReimbursementEntry`, the model its record port returns,
  is exposed with the port.
- **Analysis scope**: production classes only. Test classes are excluded because the fixtures
  deliberately break the rules. Class files that Spring's AOT processing generated during the native
  build (`$$SpringCGLIB$$`, `__Bean*`, `__ApplicationContextInitializer`) stay in the output
  directory and are excluded too; they are build output, not source.

## Validation Rules

Each row names the rule, the production scope it matches, and the counterexample that must fail. The
rules run in `HexagonalArchitectureTest`; fixtures live next to the packages they stand for.

| Rule | Production scope | Counterexample and test |
|---|---|---|
| jFoundry guards and Hexagonal conventions (`JFoundryRules.hexagonalStrictGuards()`) | all production classes of `expenseapproval` and `boot` | supplied by jFoundry; none in this repository |
| Role rules over the whole scope | all production classes | `RoleBearingCompositionRootFixture`, a secondary adapter in `boot` that names a primary port, is rejected by `compositionRootScopeKeepsTheRoleChecks` |
| Unit boundaries: outside code enters through primary ports (`JFoundryRules.hexagonal(options)`) | all production classes outside `boot` | `OutsideUnitReachingInternalsFixture` is rejected by `unitBoundaryRuleRejectsCodeOutsideTheUnitThatNamesItsInternals`; `OutsideUnitUsingPrimaryPortFixture` is accepted by `unitBoundaryRuleAcceptsCodeOutsideTheUnitThatUsesAPrimaryPort` |
| The composition root is excluded from the boundary check only | `boot` | `compositionRootWouldFailTheUnitBoundariesWithoutItsScopeExclusion` shows that the exclusion is what lets the wiring pass |
| Driving adapters depend on the unit through the inbound contract only | driving adapters in `adapter.in` | `DrivingAdapterNamingInternalsFixture` names an application service and is rejected by `drivingAdapterRuleRejectsAnAdapterThatNamesAnApplicationService` |
| The inbound contract owns its vocabulary | `port.in`, `view` and `failure` packages | `PortNamingInternalsFixture` references a query service and `PortReturningDomainIdFixture` returns a domain id without a caller |
| Shared views are independent of both port directions | all application `view` packages | `DirectionalViewFixture` uses an inbound item id and fails `sharedViewsAreDirectionNeutral` |
| Every application-core package declares `@Application` | packages under `application` that hold code | `ApplicationPackageWithoutRoleFixture` sits in a package without a role and is rejected by `applicationRoleRuleRejectsAnApplicationPackageWithoutARole` |
| Application services have at most seven constructor parameters | concrete classes of the application core | `WideApplicationServiceFixture` takes eight and is rejected by `serviceWidthRuleRejectsAServiceWithTooManyCollaborators` |
| No class of the unit depends on the composition root | all production classes | `UnitReachingCompositionRootFixture` is rejected by `compositionRootRuleOfTheUnitStructureRejectsAUnitClassThatReachesTheRoot` |
| The scope of the structure rules has a floor | all production classes | `unitStructureScopeHasAFloor` fails when the adapter or annotated port counts drop below their floors or a required package role disappears |
| The analysis holds source classes only: no test class and no class generated by AOT | all production classes | `analysisHoldsSourceClassesOnly`; proven live on 2026-12-21 against an output directory that still held 23 generated classes |
| The unit is declared once and exposes primary ports | all production classes | `expenseApprovalIsTheOnlyArchitecturalUnit` fails when the declaration is removed or a second unit appears |
| The application core is runtime neutral | production classes in `..expenseapproval.application..` and `..expenseapproval.domain..` | `RuntimeLeakingApplicationFixture` and `RuntimeLeakingDomainFixture` are rejected by `runtimeNeutralityRuleRejectsRuntimeTypesInTheCore`; `runtimeNeutralityScopeIsTheProductionCore` pins the matched scope |
| The unit does not depend on the composition root | production classes in `..expenseapproval..` | `UnitReachingCompositionRootFixture` is rejected by `unitMayNotDependOnTheCompositionRoot` |
| Adapters sit in their packages | production classes that implement the ports, and `ReimbursementTaskHandlers` | no counterexample yet; see Open Questions |
| jMolecules DDD, CQRS and aggregate repository conventions | all production classes | supplied by jFoundry; none in this repository |

The five structure rules are enabled together by `JFoundryRules.hexagonalUnitStructure`; the
counterexample tests run each rule on its own, as `HexagonalUnitStructureRules` allows.

Rule sources: the runtime-neutrality rule and the composition-root rule are project policies; the
inbound access policy is an architecture decision that jFoundry's optional structure rules enforce;
the unit boundaries and the role rules are constraints of the selected architecture; the guards and
conventions are jFoundry conventions.

**Liveness proofs** (2026-12-21):

- Runtime neutrality: with Spring removed from the forbidden packages,
  `runtimeNeutralityRuleRejectsRuntimeTypesInTheCore` failed with "Expecting code to raise a
  throwable"; the rule was restored afterwards.
- Unit structure: the same five rules reported 29 violations on `hexagonal/mybatis-plus` before the
  contract was moved. Each counterexample test now feeds one fixture together with the production
  classes and expects the rule to name the fixture.
- Unit boundaries: a fixture that is checked alone passes for the wrong reason, because jMolecules
  evaluates unit boundaries only between the classes a rule is given. The tests therefore feed the
  unit's production classes together with the fixture, and `only(...)` asserts that the fixture was
  imported.
- Composition-root exclusion: `compositionRootWouldFailTheUnitBoundariesWithoutItsScopeExclusion`
  runs the same options without the scope and expects the wiring to be reported.

## Durable Decisions

1. **The composition root lives outside the unit** (`io.huahill.jfoundry.demo.boot`). Rejected:
   `expenseapproval.boot` inside the unit, the earlier layout. Inside the unit the wiring was an
   intra-unit reference, so the unit boundary rule passed without excluding anything and said
   nothing about outside callers.
2. **The unit exposes primary ports only.** Rejected: the jMolecules default, which exposes primary
   adapters and would let outside code name the driving adapters.
3. **The application core is runtime neutral by a project rule.** Rejected: relying on jFoundry's
   persistence-detail guard, which forbids persistence packages but not `@Component` or Jakarta
   types in the core.
4. **The analysis ignores generated proxy classes.** Rejected: requiring `mvn clean` before every
   test run, which nobody remembers after the native build and which would turn the runtime
   neutrality rule red with about 1,600 false violations.
5. **The inbound access policy is port-only, with a contract-owned vocabulary.** Rejected: direct
   application access, a valid choice that the `onion/mybatis-plus` branch already shows and that
   would leave this branch without the inbound boundary; primitives in port signatures, which would
   give up the typed contract; ports that expose domain value objects, which would couple
   adapters to the domain model. The contract test exercises this choice before any adapter calls the port. Decided on 2026-12-21 after an
   external architecture review.
6. **Every application-core package declares its role.** Rejected: a role on the root package only,
   which the jMolecules role rules cannot see in sub-packages.
7. **The final approval is three collaborators.** Rejected: one coordinator with nine constructor
   parameters, which had taken over the whole flow; a parameter object, which would hide the same
   nine dependencies.

## Documented Exceptions and Risks

- Contract types without a role (commands, ids, the actor, read models) are invisible to the
  jMolecules role rules. The structure rules read package locations and cover them.
- A type without a role is invisible to the role rules. The unit boundary rule still covers it,
  because it is package based.

## Open Questions

- The adapter-placement rules have no counterexample fixtures yet.
