package com.iscms.backend.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.properties.CanBeAnnotated;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;
import org.springframework.data.repository.Repository;

import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ModularArchitectureTest {

    private static final String BASE_PACKAGE = "com.iscms.backend";
    private static final List<String> MODULES = List.of(
            "security",
            "masterdata",
            "purchase",
            "sales",
            "warehouse",
            "inventory",
            "reporting",
            "notification",
            "audit",
            "integration"
    );

    private final JavaClasses importedClasses = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    @Test
    void modulesMustNotAccessRepositoriesOfOtherModules() {
        for (String sourceModule : MODULES) {
            for (String targetModule : MODULES) {
                if (sourceModule.equals(targetModule)) {
                    continue;
                }
                DescribedPredicate<JavaClass> targetRepositories = JavaClass.Predicates
                        .resideInAPackage(BASE_PACKAGE + "." + targetModule + "..")
                        .and(JavaClass.Predicates.assignableTo(Repository.class));

                noClasses()
                        .that().resideInAPackage(BASE_PACKAGE + "." + sourceModule + "..")
                        .should().dependOnClassesThat(targetRepositories)
                        .allowEmptyShould(true)
                        .because("Module '" + sourceModule + "' must not access repositories of module '" + targetModule + "'")
                        .check(importedClasses);
            }
        }
    }

    @Test
    void entitiesMustNotReferenceEntitiesOfOtherModules() {
        for (String sourceModule : MODULES) {
            for (String targetModule : MODULES) {
                if (sourceModule.equals(targetModule)) {
                    continue;
                }
                DescribedPredicate<JavaClass> targetEntities = JavaClass.Predicates
                        .resideInAPackage(BASE_PACKAGE + "." + targetModule + "..")
                        .and(CanBeAnnotated.Predicates.annotatedWith(Entity.class));

                noClasses()
                        .that().resideInAPackage(BASE_PACKAGE + "." + sourceModule + "..")
                        .and().areAnnotatedWith(Entity.class)
                        .should().dependOnClassesThat(targetEntities)
                        .allowEmptyShould(true)
                        .because("Entities in '" + sourceModule + "' must not reference entities in '" + targetModule + "'")
                        .check(importedClasses);
            }
        }
    }

    @Test
    void auditModuleMustNotDependOnSecurityEntities() {
        DescribedPredicate<JavaClass> securityEntities = JavaClass.Predicates
                .resideInAPackage(BASE_PACKAGE + ".security..")
                .and(CanBeAnnotated.Predicates.annotatedWith(Entity.class));

        noClasses()
                .that().resideInAPackage(BASE_PACKAGE + ".audit..")
                .should().dependOnClassesThat(securityEntities)
                .because("Audit module must remain decoupled from security entities")
                .check(importedClasses);
    }
}
