package io.github.fjgtalampas.dasurvia;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;

/** TC-08: modules respect their boundaries. */
class ModuleBoundariesTest {

    private final ApplicationModules modules = ApplicationModules.of(DasurviaApplication.class);

    @Test
    void theAppHasTheModulesFromThePlan() {
        assertThat(modules.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
                .containsExactlyInAnyOrder("identity", "clinic", "clients", "scheduling", "audit", "database", "web");
    }

    @Test
    void modulesUseOnlyWhatTheyAreAllowedTo() {
        modules.verify();
    }

    /** INV-13: other modules can't open a connection or run SQL without going through the clinic wrapper. */
    @Test
    void onlyTheDatabaseModuleTouchesTheConnection() {
        noClasses()
                .that()
                .resideOutsideOfPackage("..dasurvia.database..")
                .should()
                .dependOnClassesThat()
                .haveFullyQualifiedName("org.springframework.jdbc.core.simple.JdbcClient")
                .orShould()
                .dependOnClassesThat()
                .haveNameMatching("javax\\.sql\\..*|java\\.sql\\.(Connection|DriverManager)|.*\\.JdbcTemplate"
                        + "|.*\\.NamedParameterJdbcTemplate|org\\.springframework\\.transaction\\..*")
                .check(new ClassFileImporter()
                        .withImportOption(new ImportOption.DoNotIncludeTests())
                        .importPackagesOf(DasurviaApplication.class));
    }
}
