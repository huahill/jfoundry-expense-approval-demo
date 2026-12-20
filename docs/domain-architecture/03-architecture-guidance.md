# Architecture Guidance

Decisions and validation rules of the `onion/mybatis-plus` branch. Business meaning is in
[01-domain-modeling.md](01-domain-modeling.md); the jFoundry landing is in
[04-jfoundry-implementation-guidance.md](04-jfoundry-implementation-guidance.md).

## Selected Style

Onion Architecture, simplified variant, with native jMolecules ring annotations. The command side
uses an aggregate with explicit command and handler types; the query side reads views and
projections. CQRS is used without Event Sourcing.

There is one architectural unit, `expenseapproval`, declared with `@Onion(exposes = APPLICATION)`.
It contains the three rings. Hexagonal vocabulary (`port.in`, `port.out`, `@PrimaryPort`) is not
used on this branch; a rule rejects it.

Rejected: Hexagonal Architecture, which the two `hexagonal/*` branches validate separately.

## Dependency Direction

- `domain` depends on nothing but the JDK and jFoundry's domain contracts.
- `application` depends on `domain` and on jFoundry's runtime-neutral contracts.
- `infrastructure` depends on `application` and `domain`; it owns persistence, broker, cache and
  workflow engine types, the web controllers and the Kafka listeners.
- Code outside the unit, today only the composition root `io.huahill.jfoundry.demo.boot`, may name
  the unit's application ring only. Nothing in the unit depends on `boot`.

## Responsibility Boundaries

- **Inbound access policy**: a driving adapter in `infrastructure` enters through the application
  ring's services; it does not name a secondary adapter.
- **Outbound ownership**: the application ring declares what it needs as an interface next to the
  capability that needs it (for example `PaymentStatusProjectionStore`); the implementation lives in
  the matching `infrastructure` package.
- **Composition root**: `boot` constructs beans and holds the runtime configuration. It holds no
  business rule, SQL or task handler. It is excluded from the unit boundary check because wiring has
  to name the implementations; the role rules still verify any role it declares.
- **Unit policy**: one unit, no cross-unit callers. A second unit would need its own declaration and
  an entry in the test that asserts the declared units.
- **Role declarations**: each ring is declared on its root package (`application`, `domain`,
  `infrastructure`). The unit boundary rule reads roles through parent packages so that the
  declaration reaches every type of the ring. The role rules keep jMolecules' default lookup, which
  does not, so today they see no production type; the ring direction is guarded by the
  runtime-neutrality and placement rules instead. See Open Questions.
- **Analysis scope**: production classes only. Test classes are excluded because the fixtures
  deliberately break the rules. Class files that Spring's AOT processing generated during the native
  build (`$$SpringCGLIB$$`, `__Bean*`) stay in the output directory and are excluded too; they are
  build output, not source.

## Validation Rules

Each row names the rule, the production scope it matches, and the counterexample that must fail. The
rules run in `OnionSimpleArchitectureTest`; fixtures live next to the packages they stand for.

| Rule | Production scope | Counterexample and test |
|---|---|---|
| jFoundry guards (`JFoundryRules.onionSimpleGuards()`), including "Hexagonal and Onion are not mixed" | all production classes of `expenseapproval` and `boot` | supplied by jFoundry; none in this repository |
| Ring role rules over the whole scope | all production classes | `ApplicationRingInCompositionRootFixture` names `InfrastructureRingTypeFixture` and is rejected by `compositionRootScopeKeepsTheRoleChecks` |
| Unit boundaries: outside code enters through the application ring (`JFoundryRules.onionSimple(options)`) | all production classes outside `boot` | `OutsideUnitReachingInternalsFixture` names a repository implementation and is rejected by `unitBoundaryRuleRejectsCodeOutsideTheUnitThatNamesItsInternals`; `OutsideUnitUsingApplicationRingFixture` is accepted by `unitBoundaryRuleAcceptsCodeOutsideTheUnitThatUsesTheApplicationRing` |
| The composition root is excluded from the boundary check only | `boot` | `compositionRootWouldFailTheUnitBoundariesWithoutItsScopeExclusion` shows that the exclusion is what lets the wiring pass |
| The unit is declared once and exposes the application ring | all production classes | `expenseApprovalIsTheOnlyArchitecturalUnit` fails when the declaration is removed or a second unit appears |
| The application core is runtime neutral | production classes in `..expenseapproval.application..` and `..expenseapproval.domain..` | `RuntimeLeakingApplicationFixture` and `RuntimeLeakingDomainFixture` are rejected by `runtimeNeutralityRuleRejectsRuntimeTypesInTheCore`; `runtimeNeutralityScopeIsTheProductionCore` pins the matched scope |
| The unit does not depend on the composition root | production classes in `..expenseapproval..` | `UnitReachingCompositionRootFixture` is rejected by `unitMayNotDependOnTheCompositionRoot` |
| No Hexagonal ports and no fixed command dispatcher | all production classes | no counterexample yet; see Open Questions |
| Implementations sit in their infrastructure packages | production classes that implement the application interfaces | no counterexample yet; see Open Questions |
| jMolecules DDD, CQRS and aggregate repository conventions | all production classes | supplied by jFoundry; none in this repository |

Rule sources: the runtime-neutrality rule and the composition-root rule are project policies; the
unit boundaries and the ring rules are constraints of the selected architecture; the guards are
jFoundry conventions.

**Liveness proofs** (2026-12-21):

- Runtime neutrality: the rule text is the one proven on `hexagonal/mybatis-plus`, where removing
  Spring from the forbidden packages made the counterexample test fail.
- Unit boundaries: a fixture that is checked alone passes for the wrong reason, because jMolecules
  evaluates unit boundaries only between the classes a rule is given. The tests therefore feed the
  unit's production classes together with the fixture, and `only(...)` asserts that the fixture was
  imported.
- Ring role rules consider a dependency only when both ends are among the checked classes; the
  counterexample test feeds the fixture and the infrastructure type it names.
- Composition-root exclusion: `compositionRootWouldFailTheUnitBoundariesWithoutItsScopeExclusion`
  runs the same options without the scope and expects the wiring to be reported.

## Durable Decisions

1. **The composition root lives outside the unit** (`io.huahill.jfoundry.demo.boot`). Rejected:
   `expenseapproval.boot` inside the unit, the earlier layout. Inside the unit the wiring was an
   intra-unit reference, so the unit boundary rule passed without excluding anything.
2. **The unit exposes the application ring only.** Rejected: the jMolecules default, which exposes
   the infrastructure ring and would let outside code name controllers and repository
   implementations.
3. **The boundary rule reads ring roles through parent packages.** Rejected: declaring the ring on
   every package or on every type, which would touch about twenty files of a demo whose purpose is
   not role coverage.
4. **The application core is runtime neutral by a project rule.** Rejected: relying on jFoundry's
   persistence-detail guard, which forbids persistence packages but not `@Component` or Jakarta
   types in the core.
5. **The analysis ignores generated proxy classes.** Rejected: requiring `mvn clean` before every
   test run, which nobody remembers after the native build.

## Documented Exceptions and Risks

- The role rules see no production type, because the rings are declared on root packages only. A
  dependency from the application ring to infrastructure would not be reported by them; the
  runtime-neutrality rule and the placement rules report the cases they cover.
- A type without a role is invisible to the role rules. The unit boundary rule still covers it,
  because it is package based.

## Open Questions

- Declare each ring on every package, or on the types, so that the ring role rules see the
  production code?
- The placement rules and the "no Hexagonal ports" rules have no counterexample fixtures yet.
