package de.kirchrath.andy;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "de.kirchrath.andy";

    @ArchTest
    void thatCheckingModulesShouldResultIntoAccessOfOtherModulesOnlyThroughTheirApi(JavaClasses classes) {
        // given
        var rule = ModuleRules.accessOtherModulesOnlyThroughTheirApi(ROOT);

        // when / then
        assertNoViolation(rule, classes);
    }

    @ArchTest
    void thatCheckingModulesShouldResultIntoNoCycles(JavaClasses classes) {
        // given
        var rule = ModuleRules.beFreeOfCycles(ROOT);

        // when / then
        assertNoViolation(rule, classes);
    }

    private static void assertNoViolation(ArchRule rule, JavaClasses classes) {
        var result = rule.evaluate(classes);
        assertThat(result.hasViolation()).as(result.getFailureReport().toString()).isFalse();
    }
}
