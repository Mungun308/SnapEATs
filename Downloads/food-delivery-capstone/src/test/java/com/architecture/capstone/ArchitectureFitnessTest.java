package com.architecture.capstone;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.onionArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Architectural fitness functions: the hexagonal rules are executable and fail the build when broken. */
@AnalyzeClasses(packages = "com.architecture.capstone", importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureFitnessTest {

    @ArchTest
    public static final ArchRule domain_must_not_depend_on_frameworks =
            noClasses().that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "org.springframework..", "jakarta.persistence..", "jakarta.validation..",
                            "org.hibernate..", "io.github.resilience4j..", "com.fasterxml.jackson..",
                            "io.swagger..", "io.micrometer..")
                    .because("the domain is the pure hexagon core (ADR-0001)");

    @ArchTest
    public static final ArchRule domain_must_not_depend_on_outer_layers =
            noClasses().that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage("..application..", "..infrastructure..");

    @ArchTest
    public static final ArchRule application_must_not_depend_on_infrastructure =
            noClasses().that().resideInAPackage("..application..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    public static final ArchRule hexagonal_onion_layers_are_respected =
            onionArchitecture()
                    .domainModels("..domain.model..", "..domain.vo..", "..domain.event..", "..domain.exception..",
                            "..domain.routing..")
                    .domainServices("..domain.port..")
                    .applicationServices("..application..")
                    .adapter("rest", "..infrastructure.presentation..")
                    .adapter("persistence", "..infrastructure.persistence..")
                    .adapter("payment", "..infrastructure.payment..")
                    .adapter("messaging", "..infrastructure.messaging..")
                    .adapter("catalog", "..infrastructure.catalog..")
                    .adapter("routing", "..infrastructure.routing..", "..infrastructure.config..")
                    .withOptionalLayers(true)
                    .ignoreDependency(CapstoneApplication.class, Object.class);

    @ArchTest
    public static final ArchRule adapters_must_not_know_each_other =
            slices().matching("..infrastructure.(presentation|persistence|payment|messaging|catalog|routing)..")
                    .should().notDependOnEachOther();

    @ArchTest
    public static final ArchRule controllers_must_reside_in_presentation =
            classes().that().haveSimpleNameEndingWith("Controller")
                    .should().resideInAPackage("..infrastructure.presentation..");

    @ArchTest
    public static final ArchRule ports_must_be_interfaces =
            classes().that().resideInAPackage("..domain.port..").should().beInterfaces();

    @ArchTest
    public static final ArchRule value_objects_must_be_immutable_records =
            classes().that().resideInAPackage("..domain.vo..").should().beAssignableTo(Record.class);

    @ArchTest
    public static final ArchRule jpa_entities_stay_in_persistence_adapter =
            classes().that().areAnnotatedWith("jakarta.persistence.Entity")
                    .should().resideInAPackage("..infrastructure.persistence..");
}
