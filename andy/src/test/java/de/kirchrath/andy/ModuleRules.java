package de.kirchrath.andy;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.util.Optional;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;

/** Rules for the modules of andy: every package directly below the root is a module. */
final class ModuleRules {

    private static final String API = "api";

    private ModuleRules() {
    }

    /** A module uses another module only through the api package of the other module. */
    static ArchRule accessOtherModulesOnlyThroughTheirApi(String root) {
        return ArchRuleDefinition.classes().that().resideInAPackage(root + ".*..")
                .should(accessOtherModulesOnlyThroughTheirApiCondition(root))
                .allowEmptyShould(true);
    }

    /** The modules do not depend on each other in a cycle. */
    static ArchRule beFreeOfCycles(String root) {
        return slices().matching(root + ".(*)..").should().beFreeOfCycles().allowEmptyShould(true);
    }

    private static ArchCondition<JavaClass> accessOtherModulesOnlyThroughTheirApiCondition(String root) {
        return new ArchCondition<>("access other modules only through their api package") {
            @Override
            public void check(JavaClass javaClass, ConditionEvents events) {
                var origin = module(root, javaClass.getPackageName()).orElseThrow();
                javaClass.getDirectDependenciesFromSelf().forEach(dependency -> {
                    var targetPackage = dependency.getTargetClass().getBaseComponentType().getPackageName();
                    module(root, targetPackage)
                            .filter(target -> !target.equals(origin))
                            .ifPresent(target -> events.add(new SimpleConditionEvent(dependency,
                                    isInApi(root, target, targetPackage), dependency.getDescription())));
                });
            }
        };
    }

    private static Optional<String> module(String root, String packageName) {
        if (!packageName.startsWith(root + ".")) {
            return Optional.empty();
        }
        var rest = packageName.substring(root.length() + 1);
        var end = rest.indexOf('.');
        return Optional.of(end < 0 ? rest : rest.substring(0, end));
    }

    private static boolean isInApi(String root, String module, String packageName) {
        var api = root + "." + module + "." + API;
        return packageName.equals(api) || packageName.startsWith(api + ".");
    }
}
