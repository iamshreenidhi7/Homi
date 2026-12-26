package com.homi.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Enforces the module boundaries of ARCHITECTURE.md §4.2–§4.3 and AGENTS.md §4.2. Never weaken or
 * skip these rules to make a build pass.
 */
class ModuleBoundaryTest {

    private static final List<String> MODULES = List.of("accounts", "household", "tasks", "homecare", "pantry",
            "recipes", "shopping", "wardrobe", "devices", "intelligence", "notifications", "voice");

    private static JavaClasses classes;

    @BeforeAll
    static void importProductionClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.homi");
    }

    @Test
    void commonDependsOnNoBusinessModule() {
        noClasses().that().resideInAPackage("com.homi.common..")
                .should().dependOnClassesThat().resideInAnyPackage(modulePackages())
                .check(classes);
    }

    @Test
    void modulesUseEachOtherOnlyThroughApplicationInterfacesAndEvents() {
        for (String module : MODULES) {
            String[] otherInternals = MODULES.stream()
                    .filter(other -> !other.equals(module))
                    .flatMap(other -> List.of(
                            "com.homi." + other + ".api..",
                            "com.homi." + other + ".persistence..",
                            "com.homi." + other + ".rules..",
                            "com.homi." + other + ".push..").stream())
                    .toArray(String[]::new);
            noClasses().that().resideInAPackage("com.homi." + module + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(otherInternals)
                    .allowEmptyShould(true)
                    .check(classes);
        }
    }

    @Test
    void modulesNeverUseAnotherModulesDomainExceptItsEvents() {
        for (String module : MODULES) {
            for (String other : MODULES) {
                if (other.equals(module)) {
                    continue;
                }
                noClasses().that().resideInAPackage("com.homi." + module + "..")
                        .should().dependOnClassesThat(
                                DescribedPredicate.describe(
                                        "are in " + other + ".domain but not its events",
                                        javaClass -> javaClass.getPackageName().startsWith("com.homi." + other + ".domain")
                                                && !javaClass.getPackageName().startsWith(
                                                "com.homi." + other + ".domain.events")))
                        .allowEmptyShould(true)
                        .check(classes);
            }
        }
    }

    @Test
    void controllersNeverUseRepositories() {
        noClasses().that().resideInAPackage("com.homi..api..")
                .should().dependOnClassesThat().resideInAPackage("com.homi..persistence..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void modulesHaveNoDependencyCycles() {
        slices().matching("com.homi.(*)..").should().beFreeOfCycles().check(classes);
    }

    private static String[] modulePackages() {
        return MODULES.stream().map(module -> "com.homi." + module + "..").toArray(String[]::new);
    }
}
