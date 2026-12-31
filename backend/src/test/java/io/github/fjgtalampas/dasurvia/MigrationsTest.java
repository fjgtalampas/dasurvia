package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

/** TC-22 and Accept when 11: migrations work on a database that already holds two clinics. */
class MigrationsTest {

    @Test
    void everyMigrationKeepsTheRowsOfBothClinics() {
        newDatabaseWithTwoClinicsAtV1("upgrade");
        try (var pool = TestDatabase.migratorPool("upgrade")) {
            var migrator = JdbcClient.create(pool);
            var before = rows(migrator);
            assertThat(before).containsEntry("appointment", 4L).containsEntry("organization", 2L);

            TestDatabase.flyway("upgrade").load().migrate();

            assertThat(rows(migrator)).containsAllEntriesOf(before);
        }
    }

    /** GAP-52: the table owner is under row security too. Unless the migrator bypasses it, nothing would change. */
    @Test
    void aDataMigrationChangesBothClinicsOrFailsLoudly() {
        newDatabaseWithTwoClinicsAtV1("probe");
        TestDatabase.asSuperuser(
                "DROP ROLE IF EXISTS owner_without_bypass",
                "CREATE ROLE owner_without_bypass LOGIN PASSWORD 'local-only-test' IN ROLE dasurvia_migrator");
        try (var limited = TestDatabase.pool("probe", "owner_without_bypass", "local-only-test", 2);
                var pool = TestDatabase.migratorPool("probe")) {
            assertThat(JdbcClient.create(limited).sql("UPDATE appointment SET service_name = 'x'").update())
                    .as("the silent failure this test is about")
                    .isZero();
            assertThatThrownBy(() -> withProbe().dataSource(limited).load().migrate())
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("row-level security");

            withProbe().load().migrate();

            assertThat(JdbcClient.create(pool)
                            .sql("SELECT count(*) FROM appointment WHERE service_name = 'Changed by the probe'")
                            .query(Long.class)
                            .single())
                    .isEqualTo(4);
        }
    }

    @Test
    void theSampleClinicsMatchThePlanAndCanBeLoadedTwice() {
        newDatabase("sample");
        var flyway = TestDatabase.flyway("sample").locations("classpath:db/migration", "filesystem:../db/seed");
        flyway.load().migrate();
        try (var pool = TestDatabase.migratorPool("sample")) {
            var migrator = JdbcClient.create(pool);
            migrator.sql("DELETE FROM flyway_schema_history WHERE version IS NULL").update();
            flyway.load().migrate();

            for (var expected : Map.of("branch", 1L, "practitioner", 2L, "service", 2L, "client", 5L).entrySet()) {
                assertThat(migrator.sql("SELECT count(*) FROM " + expected.getKey() + " GROUP BY organization_id")
                                .query(Long.class)
                                .list())
                        .as(expected.getKey())
                        .isEqualTo(List.of(expected.getValue(), expected.getValue()));
            }
        }
    }

    private static FluentConfiguration withProbe() {
        return TestDatabase.flyway("probe").locations("classpath:db/migration", "classpath:db/probe");
    }

    private static void newDatabaseWithTwoClinicsAtV1(String name) {
        newDatabase(name);
        TestDatabase.flyway(name).target("1").load().migrate();
        try (var pool = TestDatabase.migratorPool(name)) {
            new ResourceDatabasePopulator(new ClassPathResource("db/two-clinics-at-v1.sql")).execute(pool);
        }
    }

    private static void newDatabase(String name) {
        TestDatabase.asSuperuser(
                "DROP DATABASE IF EXISTS " + name, "CREATE DATABASE " + name + " OWNER dasurvia_migrator");
    }

    private static Map<String, Long> rows(JdbcClient migrator) {
        var rows = new TreeMap<String, Long>();
        for (var table : migrator.sql(
                        "SELECT tablename FROM pg_tables WHERE schemaname = 'public' AND tablename <> 'flyway_schema_history'")
                .query(String.class)
                .list()) {
            rows.put(table, migrator.sql("SELECT count(*) FROM " + table).query(Long.class).single());
        }
        return rows;
    }
}
