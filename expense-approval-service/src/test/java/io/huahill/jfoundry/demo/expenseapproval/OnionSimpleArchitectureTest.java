package io.huahill.jfoundry.demo.expenseapproval;

import java.util.List;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import com.tngtech.archunit.lang.ArchRule;
import io.huahill.jfoundry.demo.boot.ApplicationRingInCompositionRootFixture;
import io.huahill.jfoundry.demo.boot.InfrastructureRingTypeFixture;
import io.huahill.jfoundry.demo.boot.OutsideUnitReachingInternalsFixture;
import io.huahill.jfoundry.demo.boot.OutsideUnitUsingApplicationRingFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.RuntimeLeakingApplicationFixture;
import io.huahill.jfoundry.demo.expenseapproval.application.approval.ApprovedExpenseAmountReader;
import io.huahill.jfoundry.demo.expenseapproval.application.payment.PaymentStatusProjectionStore;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementProcess;
import io.huahill.jfoundry.demo.expenseapproval.application.reimbursement.ReimbursementRecordStore;
import io.huahill.jfoundry.demo.expenseapproval.domain.RuntimeLeakingDomainFixture;
import io.huahill.jfoundry.demo.expenseapproval.support.ArchitectureImports.ProductionAndFixtures;
import io.huahill.jfoundry.demo.expenseapproval.support.ArchitectureImports.ProductionOnly;
import io.huahill.jfoundry.test.archunit.JFoundryRules;
import org.jmolecules.archunit.ArchitecturalUnits;
import org.jmolecules.archunit.ArchitecturalUnits.ArchitecturalUnit;
import org.jmolecules.archunit.JMoleculesArchitectureRules.StereotypeLookup;
import org.jmolecules.archunit.OnionVerificationOptions;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jmolecules.architecture.onion.Onion;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Architecture rules of the expense service.
/// The `@ArchTest` rules run over production classes only: the Onion unit in `expenseapproval` and
/// the composition root in `boot`. The plain `@Test` methods prove that the project rules reject a
/// counterexample; each `…Fixture` class is such a counterexample and is never part of the analysis.
@AnalyzeClasses(
        packages = {"io.huahill.jfoundry.demo.expenseapproval", "io.huahill.jfoundry.demo.boot"},
        importOptions = ProductionOnly.class)
class OnionSimpleArchitectureTest {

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
    static final ArchTests jfoundryGuards = JFoundryRules.onionSimpleGuards();

    /// Role rules over the whole scope, plus the unit boundaries of the `expenseapproval` unit.
    /// The composition root is outside the unit and wires its internals, so only the boundary
    /// check skips it; the role rules still verify any role it declares. The boundary check reads
    /// the rings through parent packages, because they are declared on the three root packages.
    @ArchTest
    static final ArchRule jfoundryOnionRules = JFoundryRules.onionSimple(unitBoundaries());

    @ArchTest
    static final ArchTests jmoleculesDddRules = JFoundryRules.jmoleculesDdd();

    @ArchTest
    static final ArchTests aggregateRepositoryRules = JFoundryRules.aggregateRepositoryConventions();

    @ArchTest
    static final ArchTests cqrsRules = JFoundryRules.cqrs();

    @ArchTest
    static final ArchRule paymentStatusProjectionStoresBelongToProjectionInfrastructure = classes()
            .that().implement(PaymentStatusProjectionStore.class)
            .should().resideInAPackage("..infrastructure.projection..");

    @ArchTest
    static final ArchRule approvedExpenseAmountReadersBelongToLookupInfrastructure = classes()
            .that().implement(ApprovedExpenseAmountReader.class)
            .should().resideInAPackage("..infrastructure.lookup..");

    @ArchTest
    static final ArchRule reimbursementProcessesBelongToWorkflowInfrastructure = classes()
            .that().implement(ReimbursementProcess.class)
            .should().resideInAPackage("..infrastructure.workflow..");

    @ArchTest
    static final ArchRule reimbursementRecordStoresBelongToReimbursementInfrastructure = classes()
            .that().implement(ReimbursementRecordStore.class)
            .should().resideInAPackage("..infrastructure.reimbursement..");

    @ArchTest
    static final ArchRule onionDoesNotUseFixedClaimCommandDispatchers = noClasses()
            .should().haveSimpleNameContaining("ClaimCommandDispatcher");

    @ArchTest
    static final ArchRule onionDoesNotUseHexagonalPrimaryPortPackages = noClasses()
            .should().resideInAnyPackage("..port.in..", "..port.out..");

    @ArchTest
    static final ArchRule onionDoesNotUseHexagonalPrimaryPorts = noClasses()
            .should().beAnnotatedWith(PrimaryPort.class);

    /// jFoundry's own guard only keeps persistence details out of the core. This project rule also
    /// keeps runtime types out, so the core stays neutral between runtimes.
    @ArchTest
    static final ArchRule applicationCoreIsRuntimeNeutral = noClasses()
            .that().resideInAnyPackage("..expenseapproval.application..", "..expenseapproval.domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "jakarta..", "com.baomidou..", "io.quarkus..", "io.helidon..")
            .because("the application core depends on jFoundry contracts only; "
                    + "runtime types belong to infrastructure and the composition root");

    @ArchTest
    static final ArchRule unitDoesNotDependOnCompositionRoot = noClasses()
            .that().resideInAPackage("io.huahill.jfoundry.demo.expenseapproval..")
            .should().dependOnClassesThat().resideInAPackage("io.huahill.jfoundry.demo.boot..")
            .because("the composition root wires the unit; a unit that reaches into it closes a wiring cycle");

    @ArchTest
    static void expenseApprovalIsTheOnlyArchitecturalUnit(JavaClasses classes) {
        List<ArchitecturalUnit> units = ArchitecturalUnits.of(classes).stream().toList();

        assertThat(units).extracting(ArchitecturalUnit::getId).containsExactly("expense-approval");
        ArchitecturalUnit unit = units.getFirst();
        assertThat(unit.getPackage().getName()).isEqualTo(UNIT);
        assertThat(unit.getPackage().getAnnotationOfType(Onion.class).exposes())
                .containsExactly(Onion.Exposure.APPLICATION);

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
        assertThatThrownBy(() -> JFoundryRules.onionSimple(ringLookup())
                .check(productionClasses()))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ApplicationConfiguration")
                .hasMessageContaining("only exposes application ring types");
    }

    @Test
    void unitBoundaryRuleRejectsCodeOutsideTheUnitThatNamesItsInternals() {
        assertThatThrownBy(() -> JFoundryRules.onionSimple(ringLookup())
                .check(unitPlus(OutsideUnitReachingInternalsFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("OutsideUnitReachingInternalsFixture")
                .hasMessageContaining("only exposes application ring types");
    }

    @Test
    void unitBoundaryRuleAcceptsCodeOutsideTheUnitThatUsesTheApplicationRing() {
        assertThatCode(() -> JFoundryRules.onionSimple(ringLookup())
                .check(unitPlus(OutsideUnitUsingApplicationRingFixture.class)))
                .doesNotThrowAnyException();
    }

    @Test
    void compositionRootScopeKeepsTheRoleChecks() {
        // The role rules consider a dependency only when both ends are among the checked classes.
        assertThatThrownBy(() -> jfoundryOnionRules.check(
                only(ApplicationRingInCompositionRootFixture.class, InfrastructureRingTypeFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ApplicationRingInCompositionRootFixture");
    }

    @Test
    void unitMayNotDependOnTheCompositionRoot() {
        assertThatThrownBy(() -> unitDoesNotDependOnCompositionRoot
                .check(only(UnitReachingCompositionRootFixture.class)))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("UnitReachingCompositionRootFixture");
    }

    /// The unit boundary options of production, without the composition root's scope exclusion.
    private static OnionVerificationOptions ringLookup() {
        return OnionVerificationOptions.defaults()
                .withStereotypeLookup(StereotypeLookup.defaultLookup().withParentPackageTraversal());
    }

    private static OnionVerificationOptions unitBoundaries() {
        return ringLookup().withScope(resideOutsideOfPackage(COMPOSITION_ROOT + ".."));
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
