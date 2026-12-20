package com.architecture.capstone;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Hexagonal rules enforced on every build. */
@AnalyzeClasses(packages = "com.architecture.capstone", importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureFitnessTest {

    @ArchTest
    public static final ArchRule domain_must_not_depend_on_frameworks =
        noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "org.springframework..", "jakarta.persistence..", "jakarta.validation..",
                "io.github.resilience4j..", "io.swagger..", "com.fasterxml..");

    @ArchTest
    public static final ArchRule domain_must_not_depend_on_outer_layers =
        noClasses().that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..application..", "..infrastructure..");

    @ArchTest
    public static final ArchRule application_must_not_know_infrastructure_or_spring =
        noClasses().that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("..infrastructure..", "org.springframework..");

    @ArchTest
    public static final ArchRule controllers_must_reside_in_presentation =
        classes().that().haveSimpleNameEndingWith("Controller")
            .should().resideInAPackage("..infrastructure.presentation..");

    @ArchTest
    public static final ArchRule ports_are_interfaces =
        classes().that().resideInAPackage("..domain.port..").should().beInterfaces();
}
