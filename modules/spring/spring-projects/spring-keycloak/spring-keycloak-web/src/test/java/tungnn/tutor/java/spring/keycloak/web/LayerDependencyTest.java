package tungnn.tutor.java.spring.keycloak.web;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleName;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packagesOf = KeycloakWebApplication.class, importOptions = DoNotIncludeTests.class)
class LayerDependencyTest {

    private static final String ROOT = "tungnn.tutor.java.spring.keycloak.web";
    private static final String INTERFACES = ROOT + ".interfaces..";
    private static final String APPLICATION = ROOT + ".application..";
    private static final String DOMAIN = ROOT + ".domain..";
    private static final String INFRASTRUCTURE = ROOT + ".infrastructure..";

    @ArchTest
    static final ArchRule layersDependInwards = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .withOptionalLayers(true)
            .layer("interfaces")
            .definedBy(INTERFACES)
            .layer("application")
            .definedBy(APPLICATION)
            .layer("domain")
            .definedBy(DOMAIN)
            .layer("infrastructure")
            .definedBy(INFRASTRUCTURE)
            .whereLayer("interfaces")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("infrastructure")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("application")
            .mayOnlyBeAccessedByLayers("interfaces", "infrastructure")
            .whereLayer("domain")
            .mayOnlyBeAccessedByLayers("interfaces", "application", "infrastructure");

    @ArchTest
    static final ArchRule onlyTheApplicationStaysInTheRootPackage = classes()
            .that()
            .resideInAPackage(ROOT)
            .should()
            .haveSimpleNameEndingWith("Application")
            .orShould()
            .haveSimpleName("package-info");

    @ArchTest
    static final ArchRule domainIsFreeOfWebAndBoot = noClasses()
            .that()
            .resideInAPackage(DOMAIN)
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "org.springframework.web..",
                    "org.springframework.http..",
                    "org.springframework.boot..",
                    "jakarta.servlet..")
            .allowEmptyShould(true);

    @ArchTest
    static final ArchRule interfacesGoThroughServices = noClasses()
            .that()
            .resideInAPackage(INTERFACES)
            .should()
            .dependOnClassesThat(assignableTo("org.springframework.data.repository.Repository")
                    .or(assignableTo("jakarta.persistence.EntityManager"))
                    .or(assignableTo("org.springframework.batch.core.launch.JobOperator"))
                    .or(assignableTo("org.springframework.security.oauth2.jwt.JwtEncoder"))
                    .or(resideInAPackage("org.springframework..")
                            .and(simpleNameEndingWith("Template"))
                            .and(not(simpleName("UriTemplate")))))
            .allowEmptyShould(true);
}
