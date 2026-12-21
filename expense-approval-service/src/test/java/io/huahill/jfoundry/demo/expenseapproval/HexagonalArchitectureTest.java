package io.huahill.jfoundry.demo.expenseapproval;

import java.util.List;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaPackage;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import com.tngtech.archunit.lang.ArchRule;
import io.huahill.jfoundry.demo.boot.OutsideUnitReachingInternalsFixture;
import io.huahill.jfoundry.demo.boot.OutsideUnitUsingPrimaryPortFixture;
import io.huahill.jfoundry.demo.boot.RoleBearingCompositionRootFixture;
import io.huahill.jfoundry.demo.expenseapproval.adapter.in.DrivingAdapterNamingInternalsFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.RuntimeLeakingApplicationFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.WideApplicationServiceFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.port.out.ApprovedExpenseAmountPort;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.PortNamingInternalsFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.claim.command.port.in.PortReturningDomainIdFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.port.out.PaymentStatusProjectionPort;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementProcessPort;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.port.out.ReimbursementRecordPort;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.view.DirectionalViewFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.unmarked.ApplicationPackageWithoutRoleFixture;
import io.huahill.jfoundry.demo.expenseapproval.domain.RuntimeLeakingDomainFixture;
import io.huahill.jfoundry.demo.expenseapproval.support.ArchitectureImports.ProductionAndFixtures;
import io.huahill.jfoundry.demo.expenseapproval.support.ArchitectureImports.ProductionOnly;
import io.huahill.jfoundry.test.archunit.HexagonalAdapterPackageConvention;
import io.huahill.jfoundry.test.archunit.HexagonalUnitStructureOptions;
import io.huahill.jfoundry.test.archunit.HexagonalUnitStructureRules;
import io.huahill.jfoundry.test.archunit.JFoundryRules;
import org.jmolecules.archunit.ArchitecturalUnits;
import org.jmolecules.archunit.ArchitecturalUnits.ArchitecturalUnit;
import org.jmolecules.archunit.HexagonalVerificationOptions;
import org.jmolecules.architecture.hexagonal.Application;
import org.jmolecules.architecture.hexagonal.Hexagon;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Architecture rules of the expense service.
/// The `@ArchTest` rules run over production classes only: the hexagon in `expenseapproval` and the
/// composition root in `boot`. The plain `@Test` methods prove that the project rules reject a
/// counterexample; each `…Fixture` class is such a counterexample and is never part of the analysis.
@AnalyzeClasses(
        packages = {"io.huahill.jfoundry.demo.expenseapproval", "io.huahill.jfoundry.demo.boot"},
        importOptions = ProductionOnly.class)
class HexagonalArchitectureTest {

    private static final String UNIT = "io.huahill.jfoundry.demo.expenseapproval";

    private static final String COMPOSITION_ROOT = "io.huahill.jfoundry.demo.boot";

    private static final DescribedPredicate<JavaClass> FIXTURE = JavaClass.Predicates.simpleNameEndingWith("Fixture");

    private static final DescribedPredicate<JavaClass> IN_UNIT = DescribedPredicate.describe(
            "part of the expense approval unit",
            javaClass -> javaClass.getPackageName().equals(UNIT)
                    || javaClass.getPackageName().startsWith(UNIT + "."));

    private static final DescribedPredicate<JavaClass> UNIT_PRODUCTION = DescribedPredicate.not(FIXTURE).and(IN_UNIT);

    /// The analyzed packages with their production classes and fixtures, for the counterexample checks.
    /// The production classes have to be there: jMolecules evaluates unit boundaries only between the
    /// classes a rule is given, so a fixture checked alone would pass for the wrong reason.
    private static final JavaClasses IMPORTED = new ClassFileImporter()
            .withImportOption(new ProductionAndFixtures())
            .importPackages(UNIT, COMPOSITION_ROOT);

    @ArchTest
    static final ArchTests jfoundryGuards = JFoundryRules.hexagonalStrictGuards();

    /// Role rules over the whole scope, plus the unit boundaries of the `expenseapproval` hexagon.
    /// The composition root is outside the unit and wires its internals, so only the boundary
    /// check skips it; the role rules still verify any role it declares.
    @ArchTest
    static final ArchRule jfoundryHexagonalRules = JFoundryRules.hexagonal(unitBoundaries());

    /// The inbound access policy and the structure of the hexagon: driving adapters depend on the
    /// unit only through its inbound contract, the contract owns its vocabulary,
    /// every application package declares its role, application services stay narrow, and nothing
    /// in the unit reaches the composition root. jMolecules role rules do not see types without a
    /// role; these rules read package locations instead.
    @ArchTest
    static final ArchRule unitStructure = JFoundryRules.hexagonalUnitStructure(unitStructureOptions());

    @ArchTest
    static final ArchRule sharedViewsAreDirectionNeutral = noClasses()
            .that().resideInAPackage("..application..view")
            .should().dependOnClassesThat().resideInAnyPackage("..port.in..", "..port.out..")
            .because("a shared view and its fields must be usable from both port directions");

    @ArchTest
    static final ArchRule adapterPackages = JFoundryRules.hexagonalAdapterPackageConvention(
            HexagonalAdapterPackageConvention.IN_OUT);

    @ArchTest
    static final ArchRule paymentStatusProjectionAdapterPackage = classes()
            .that().implement(PaymentStatusProjectionPort.class)
            .should().resideInAPackage("..adapter.out.projection..");

    @ArchTest
    static final ArchRule approvedExpenseAmountLookupAdapterPackage = classes()
            .that().implement(ApprovedExpenseAmountPort.class)
            .should().resideInAPackage("..adapter.out.lookup..");

    @ArchTest
    static final ArchRule reimbursementProcessAdapterPackage = classes()
            .that().implement(ReimbursementProcessPort.class)
            .should().resideInAPackage("..adapter.out.workflow..");

    @ArchTest
    static final ArchRule reimbursementRecordAdapterPackage = classes()
            .that().implement(ReimbursementRecordPort.class)
            .should().resideInAPackage("..adapter.out.reimbursement..");

    @ArchTest
    static final ArchRule reimbursementTaskHandlersPackage = classes()
            .that().haveSimpleName("ReimbursementTaskHandlers")
            .should().resideInAPackage("..adapter.in.workflow..");

    /// jFoundry's own guard only keeps persistence details out of the core. This project rule also
    /// keeps runtime types out, so the core stays neutral between runtimes.
    @ArchTest
    static final ArchRule applicationCoreIsRuntimeNeutral = noClasses()
            .that().resideInAnyPackage("..expenseapproval.application..", "..expenseapproval.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "com.baomidou..", "io.quarkus..", "io.helidon..")
            .because("the application core depends on jFoundry contracts only; "
                    + "runtime types belong to adapters and the composition root");

    @ArchTest
    static final ArchRule unitDoesNotDependOnCompositionRoot = noClasses()
            .that().resideInAPackage("io.huahill.jfoundry.demo.expenseapproval..")
            .should().dependOnClassesThat().resideInAPackage("io.huahill.jfoundry.demo.boot..")
            .because("the composition root wires the unit; a unit that reaches into it closes a wiring cycle");

    @ArchTest
    static final ArchTests jmoleculesDddRules = JFoundryRules.jmoleculesDdd();

    @ArchTest
    static final ArchTests aggregateRepositoryRules = JFoundryRules.aggregateRepositoryConventions();

    @ArchTest
    static final ArchTests cqrsRules = JFoundryRules.cqrs();

    @ArchTest
    static void expenseApprovalIsTheOnlyArchitecturalUnit(JavaClasses classes) {
        List<ArchitecturalUnit> units = ArchitecturalUnits.of(classes).stream().toList();

        assertThat(units).extracting(ArchitecturalUnit::getId).containsExactly("expense-approval");
        ArchitecturalUnit unit = units.getFirst();
        assertThat(unit.getPackage().getName()).isEqualTo(UNIT);
        assertThat(unit.getPackage().getAnnotationOfType(Hexagon.class).exposes())
                .containsExactly(Hexagon.Exposure.PRIMARY_PORTS);

        assertThat(classesIn(classes, UNIT)).isNotEmpty().allMatch(unit::contains);
        assertThat(classesIn(classes, COMPOSITION_ROOT)).isNotEmpty().noneMatch(unit::contains);
    }

    @ArchTest
    static void analysisHoldsSourceClassesOnly(JavaClasses classes) {
        // A native build leaves generated classes in the output directory; the import options skip them.
        assertThat(classes).noneMatch(javaClass -> javaClass.getSimpleName().contains("$$SpringCGLIB$$")
                || javaClass.getSimpleName().contains("__Bean")
                || javaClass.getSimpleName().endsWith("__ApplicationContextInitializer"));
    }

    @ArchTest
    static void unitStructureScopeHasAFloor(JavaClasses classes) {
        // Each structure rule fails when it finds nothing to check, but passes when it finds less.
        // These floors keep a renamed package from silently shrinking what the rules see.
        assertThat(classes.that(JavaClass.Predicates.resideInAnyPackage("..expenseapproval.adapter.in..")))
                .hasSizeGreaterThanOrEqualTo(10);
        assertThat(classes.that(JavaClass.Predicates.resideInAnyPackage("..port.in..")))
                .hasSizeGreaterThanOrEqualTo(20);
        assertThat(classes.stream().filter(JavaClass::isInterface)
                .filter(type -> type.isAnnotatedWith(PrimaryPort.class))).hasSizeGreaterThanOrEqualTo(14);
        assertThat(classes.stream().filter(JavaClass::isInterface)
                .filter(type -> type.isAnnotatedWith(SecondaryPort.class))).hasSizeGreaterThanOrEqualTo(5);
        assertThat(classes.getPackage(UNIT + ".application.reimbursement.port.out")
                .isAnnotatedWith(SecondaryPort.class)).isTrue();
        for (String corePackage : List.of("approval", "claim.command.handler", "claim.query",
                "reimbursement", "payment")) {
            JavaPackage applicationPackage = classes.getPackage(UNIT + ".application." + corePackage);
            assertThat(applicationPackage.isAnnotatedWith(Application.class))
                    .as("application package %s declares its role", corePackage)
                    .isTrue();
        }
    }

    @ArchTest
    static void runtimeNeutralityScopeIsTheProductionCore(JavaClasses classes) {
        JavaClasses core = classes.that(JavaClass.Predicates.resideInAnyPackage(
                "..expenseapproval.application..", "..expenseapproval.domain.."));

        assertThat(core)
                .isNotEmpty()
                .anyMatch(javaClass -> javaClass.getSimpleName().equals("ExpenseClaim"))
                .anyMatch(javaClass -> javaClass.getSimpleName().equals("FinalApprovalCoordinator"))
                .noneMatch(FIXTURE);
    }

    @Test
    void runtimeNeutralityRuleRejectsRuntimeTypesInTheCore() {
        JavaClasses core = only(RuntimeLeakingApplicationFixture.class, RuntimeLeakingDomainFixture.class);

        assertThatThrownBy(() -> applicationCoreIsRuntimeNeutral.check(core))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("RuntimeLeakingApplicationFixture")
                .hasMessageContaining("RuntimeLeakingDomainFixture");
    }

    @Test
    void compositionRootWouldFailTheUnitBoundariesWithoutItsScopeExclusion() {
        assertThatThrownBy(() -> JFoundryRules.hexagonal(HexagonalVerificationOptions.defaults())
                .check(productionClasses()))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ApplicationConfiguration")
                .hasMessageContaining("only exposes primary ports");
    }

    @Test
    void unitBoundaryRuleRejectsCodeOutsideTheUnitThatNamesItsInternals() {
        assertThatThrownBy(() -> JFoundryRules.hexagonal(HexagonalVerificationOptions.defaults())
                .check(unitPlus(OutsideUnitReachingInternalsFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("OutsideUnitReachingInternalsFixture")
                .hasMessageContaining("only exposes primary ports");
    }

    @Test
    void unitBoundaryRuleAcceptsCodeOutsideTheUnitThatUsesAPrimaryPort() {
        assertThatCode(() -> JFoundryRules.hexagonal(HexagonalVerificationOptions.defaults())
                .check(unitPlus(OutsideUnitUsingPrimaryPortFixture.class)))
                .doesNotThrowAnyException();
    }

    @Test
    void compositionRootScopeKeepsTheRoleChecks() {
        assertThatThrownBy(() -> jfoundryHexagonalRules.check(only(RoleBearingCompositionRootFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("RoleBearingCompositionRootFixture");
    }

    @Test
    void unitMayNotDependOnTheCompositionRoot() {
        assertThatThrownBy(() -> unitDoesNotDependOnCompositionRoot
                .check(only(UnitReachingCompositionRootFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("UnitReachingCompositionRootFixture");
    }

    @Test
    void drivingAdapterRuleRejectsAnAdapterThatNamesAnApplicationService() {
        assertThatThrownBy(() -> HexagonalUnitStructureRules.drivingAdaptersUseOnlyTheInboundContract()
                .check(unitPlus(DrivingAdapterNamingInternalsFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("DrivingAdapterNamingInternalsFixture")
                .hasMessageContaining("PaymentResultProjector");
    }

    @Test
    void inboundContractRuleRejectsAContractTypeThatReachesApplicationInternals() {
        assertThatThrownBy(() -> HexagonalUnitStructureRules.inboundContractStaysOutOfApplicationInternals()
                .check(unitPlus(PortNamingInternalsFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("PortNamingInternalsFixture")
                .hasMessageContaining("ExpenseClaimQueryService");
    }

    @Test
    void inboundContractRejectsADomainIdBeforeAnyAdapterUsesIt() {
        assertThatThrownBy(() -> HexagonalUnitStructureRules.inboundContractStaysOutOfApplicationInternals()
                .check(unitPlus(PortReturningDomainIdFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("PortReturningDomainIdFixture")
                .hasMessageContaining("ExpenseClaimId");
    }

    @Test
    void sharedViewCannotNameAnInboundIdentifier() {
        assertThatThrownBy(() -> sharedViewsAreDirectionNeutral.check(only(DirectionalViewFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("DirectionalViewFixture")
                .hasMessageContaining("ItemId");
    }

    @Test
    void applicationRoleRuleRejectsAnApplicationPackageWithoutARole() {
        assertThatThrownBy(() -> HexagonalUnitStructureRules.applicationCorePackagesDeclareTheirRole()
                .check(unitPlus(ApplicationPackageWithoutRoleFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("io.huahill.jfoundry.demo.expenseapproval.application.unmarked");
    }

    @Test
    void serviceWidthRuleRejectsAServiceWithTooManyCollaborators() {
        assertThatThrownBy(() -> HexagonalUnitStructureRules
                .applicationServicesStayNarrow(unitStructureOptions())
                .check(unitPlus(WideApplicationServiceFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("WideApplicationServiceFixture")
                .hasMessageContaining("8 parameters");
    }

    @Test
    void compositionRootRuleOfTheUnitStructureRejectsAUnitClassThatReachesTheRoot() {
        assertThatThrownBy(() -> HexagonalUnitStructureRules
                .unitsMustNotDependOnTheCompositionRoot(unitStructureOptions())
                .check(unitPlus(UnitReachingCompositionRootFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("UnitReachingCompositionRootFixture");
    }

    private static HexagonalUnitStructureOptions unitStructureOptions() {
        return HexagonalUnitStructureOptions.builder()
                .compositionRoot(COMPOSITION_ROOT + "..")
                .build();
    }

    private static HexagonalVerificationOptions unitBoundaries() {
        return HexagonalVerificationOptions.defaults()
                .withScope(resideOutsideOfPackage(COMPOSITION_ROOT + ".."));
    }

    private static JavaClasses classesIn(JavaClasses classes, String packageName) {
        return classes.that(JavaClass.Predicates.resideInAPackage(packageName + ".."));
    }

    /// Every production class of the analyzed packages.
    private static JavaClasses productionClasses() {
        return IMPORTED.that(DescribedPredicate.not(FIXTURE));
    }

    /// The production classes of the unit together with fixtures that stand in for code outside it.
    private static JavaClasses unitPlus(Class<?>... fixtures) {
        return IMPORTED.that(UNIT_PRODUCTION.or(JavaClass.Predicates.belongToAnyOf(fixtures)));
    }

    private static JavaClasses only(Class<?>... fixtures) {
        JavaClasses classes = IMPORTED.that(JavaClass.Predicates.belongToAnyOf(fixtures));
        assertThat(classes).as("imported fixtures %s", List.of(fixtures)).hasSize(fixtures.length);
        return classes;
    }
}
