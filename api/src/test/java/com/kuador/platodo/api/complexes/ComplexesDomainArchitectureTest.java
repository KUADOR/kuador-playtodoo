package com.kuador.platodo.api.complexes;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * ADR-007: the domain of Complexes and courts, including the events other modules consume (ADR-008), knows no
 * framework nor infrastructure, so a consumer depends only on plain records.
 */
class ComplexesDomainArchitectureTest {

    private static final String DOMAIN = "com.kuador.platodo.api.complexes.domain..";

    @Test
    void theDomainDoesNotDependOnFrameworksOrInfrastructure() {
        JavaClasses domain = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.kuador.platodo.api.complexes.domain");

        noClasses().that().resideInAPackage(DOMAIN)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "jakarta..", "org.hibernate..",
                        "com.kuador.platodo.api.complexes.infrastructure..")
                .check(domain);
    }
}
