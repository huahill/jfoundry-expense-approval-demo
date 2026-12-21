package io.huahill.jfoundry.demo.expenseapproval.support;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.importer.Location;

/// Import options shared by the architecture tests of the expense service.
public final class ArchitectureImports {

    private ArchitectureImports() {
    }

    /// Whether a location holds a class that Spring's AOT processing generated: a CGLIB proxy, or
    /// one of the bean definition and registration classes it writes next to the source class.
    static boolean isGeneratedByAot(Location location) {
        return location.contains("$$SpringCGLIB$$")
                || location.contains("$$EnhancerBySpringCGLIB$$")
                || location.contains("__Bean")
                || location.contains("__ApplicationContextInitializer");
    }

    /// Whether a location holds one of the `…Fixture` counterexample classes of the test tree.
    static boolean isFixture(Location location) {
        return !ImportOption.Predefined.DO_NOT_INCLUDE_TESTS.includes(location) && location.contains("Fixture");
    }

    /// Production classes only: the analysis scope of the `@ArchTest` rules.
    /// Test classes stay out because the fixtures deliberately break the rules.
    /// The native build leaves the classes that Spring's AOT processing generated as class files in
    /// the output directory; they are build output, not source, so the rules ignore them.
    public static final class ProductionOnly implements ImportOption {

        @Override
        public boolean includes(Location location) {
            return ImportOption.Predefined.DO_NOT_INCLUDE_TESTS.includes(location) && !isGeneratedByAot(location);
        }
    }

    /// Production classes plus the `…Fixture` classes, for the checks that feed a fixture to a rule.
    public static final class ProductionAndFixtures implements ImportOption {

        @Override
        public boolean includes(Location location) {
            return !isGeneratedByAot(location)
                    && (ImportOption.Predefined.DO_NOT_INCLUDE_TESTS.includes(location) || isFixture(location));
        }
    }
}
