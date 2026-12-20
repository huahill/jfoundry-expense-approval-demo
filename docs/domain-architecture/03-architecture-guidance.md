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

## Dependency Direction

- `domain` depends on nothing but the JDK and jFoundry's domain contracts.
- `application` depends on `domain` and on jFoundry's runtime-neutral contracts.
- `adapter.in` names primary ports and the models those ports reach: commands, views and failures.
- `adapter.out` implements the secondary ports and owns persistence, broker, cache and workflow
  engine types.
- Code outside the unit, today only the composition root `io.huahill.jfoundry.demo.boot`, may name
  the unit's primary ports only. Nothing in the unit depends on `boot`.

## Responsibility Boundaries

- **Inbound access policy**: a driving adapter names a primary port and its contract models; it does
  not name an application service, a domain type or a secondary port.
- **Outbound ownership**: each capability owns its secondary ports in `port.out`; the adapter that
  fulfils a port lives in the matching `adapter.out` package.
- **Composition root**: `boot` constructs beans and holds the runtime configuration. It holds no
  business rule, SQL or task handler. It is excluded from the unit boundary check because wiring has
  to name the implementations; the role rules still verify any role it declares.
- **Unit policy**: one unit, no cross-unit callers. A second unit would need its own declaration and
  an entry in the test that asserts the declared units.
- **Role declarations**: ports and adapters carry their role on the type. `@Application` is declared
  on the root `application` package only, and a role declared on a package does not reach its
  sub-packages, so the jMolecules role rules see no application type. The application core is
  guarded by the runtime-neutrality and adapter-placement rules instead; see Open Questions.
- **Analysis scope**: production classes only. Test classes are excluded because the fixtures
  deliberately break the rules. Class files that Spring's AOT processing generated during the native
  build (`$$SpringCGLIB$$`, `__Bean*`) stay in the output directory and are excluded too; they are
  build output, not source.

## Validation Rules

Each row names the rule, the production scope it matches, and the counterexample that must fail. The
rules run in `HexagonalArchitectureTest`; fixtures live next to the packages they stand for.

| Rule | Production scope | Counterexample and test |
|---|---|---|
| jFoundry guards and Hexagonal conventions (`JFoundryRules.hexagonalStrictGuards()`) | all production classes of `expenseapproval` and `boot` | supplied by jFoundry; none in this repository |
| Role rules over the whole scope | all production classes | `RoleBearingCompositionRootFixture`, a secondary adapter in `boot` that names a primary port, is rejected by `compositionRootScopeKeepsTheRoleChecks` |
| Unit boundaries: outside code enters through primary ports (`JFoundryRules.hexagonal(options)`) | all production classes outside `boot` | `OutsideUnitReachingInternalsFixture` is rejected by `unitBoundaryRuleRejectsCodeOutsideTheUnitThatNamesItsInternals`; `OutsideUnitUsingPrimaryPortFixture` is accepted by `unitBoundaryRuleAcceptsCodeOutsideTheUnitThatUsesAPrimaryPort` |
| The composition root is excluded from the boundary check only | `boot` | `compositionRootWouldFailTheUnitBoundariesWithoutItsScopeExclusion` shows that the exclusion is what lets the wiring pass |
| The unit is declared once and exposes primary ports | all production classes | `expenseApprovalIsTheOnlyArchitecturalUnit` fails when the declaration is removed or a second unit appears |
| The application core is runtime neutral | production classes in `..expenseapproval.application..` and `..expenseapproval.domain..` | `RuntimeLeakingApplicationFixture` and `RuntimeLeakingDomainFixture` are rejected by `runtimeNeutralityRuleRejectsRuntimeTypesInTheCore`; `runtimeNeutralityScopeIsTheProductionCore` pins the matched scope |
| The unit does not depend on the composition root | production classes in `..expenseapproval..` | `UnitReachingCompositionRootFixture` is rejected by `unitMayNotDependOnTheCompositionRoot` |
| Adapters sit in their packages | production classes that implement the ports, and `ReimbursementTaskHandlers` | no counterexample yet; see Open Questions |
| jMolecules DDD, CQRS and aggregate repository conventions | all production classes | supplied by jFoundry; none in this repository |

Rule sources: the runtime-neutrality rule and the composition-root rule are project policies; the
unit boundaries and the role rules are constraints of the selected architecture; the guards and
conventions are jFoundry conventions.

**Liveness proofs** (2026-12-21):

- Runtime neutrality: with Spring removed from the forbidden packages,
  `runtimeNeutralityRuleRejectsRuntimeTypesInTheCore` failed with "Expecting code to raise a
  throwable"; the rule was restored afterwards.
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

## Documented Exceptions and Risks

- jMolecules' optional unit-structure rules (`JFoundryRules.hexagonalUnitStructure`) are not
  adopted. They report violations of three kinds: the inbound contract of the query side reaches
  application internals, application packages lack `@Application`, and `FinalApprovalCoordinator`
  has nine constructor parameters (31 violations on `hexagonal/mybatis-plus`).
- A type without a role is invisible to the role rules. The unit boundary rule still covers it,
  because it is package based.

## Open Questions

- Adopt the unit-structure rules (port-only inbound policy, `@Application` on every application
  package, at most seven constructor parameters), or keep them out of the demo?
- The adapter-placement rules have no counterexample fixtures yet.
