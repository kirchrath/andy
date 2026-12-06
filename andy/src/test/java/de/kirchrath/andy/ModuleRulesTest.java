package de.kirchrath.andy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.importer.ClassFileImporter;

class ModuleRulesTest {

    private static final String BOUNDARY = "de.kirchrath.andy.fixture.boundary";
    private static final String CYCLE = "de.kirchrath.andy.fixture.cycle";

    @Test
    void thatAccessingTheApiOfAnotherModuleShouldResultIntoNoViolation() {
        // given
        var classes = new ClassFileImporter().importPackages(BOUNDARY + ".alpha", BOUNDARY + ".beta");

        // when
        var result = ModuleRules.accessOtherModulesOnlyThroughTheirApi(BOUNDARY).evaluate(classes);

        // then
        assertThat(result.hasViolation()).as(result.getFailureReport().toString()).isFalse();
    }

    @Test
    void thatAccessingTheInternalsOfAnotherModuleShouldResultIntoAViolation() {
        // given
        var classes = new ClassFileImporter().importPackages(BOUNDARY);

        // when
        var result = ModuleRules.accessOtherModulesOnlyThroughTheirApi(BOUNDARY).evaluate(classes);

        // then
        assertThat(result.getFailureReport().getDetails()).isNotEmpty()
                .allSatisfy(detail -> assertThat(detail).contains("Gamma").contains("AlphaService"));
    }

    @Test
    void thatModulesWithoutCycleShouldResultIntoNoViolation() {
        // given
        var classes = new ClassFileImporter().importPackages(BOUNDARY + ".alpha", BOUNDARY + ".beta");

        // when
        var result = ModuleRules.beFreeOfCycles(BOUNDARY).evaluate(classes);

        // then
        assertThat(result.hasViolation()).isFalse();
    }

    @Test
    void thatModulesDependingOnEachOtherShouldResultIntoACycle() {
        // given
        var classes = new ClassFileImporter().importPackages(CYCLE);

        // when
        var result = ModuleRules.beFreeOfCycles(CYCLE).evaluate(classes);

        // then
        assertThat(result.hasViolation()).isTrue();
    }
}
