package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** TC-03 (c): what the app's own database user can't do, even if the app's code is wrong. */
class AppDatabaseUserTest {

    private static final String REFUSED = "42501";

    private static HikariDataSource pool;
    private static JdbcClient app;
    private static TestClinic mine;
    private static TestClinic other;

    @BeforeAll
    static void connect() {
        pool = TestDatabase.appPool(2);
        app = JdbcClient.create(pool);
        mine = TestClinic.create();
        other = TestClinic.create();
        insertAppointment(TestDatabase.asMigrator(), other.id(), other, other.clients().getLast());
    }

    @AfterAll
    static void disconnect() {
        pool.close();
    }

    @Test
    void hasNoSpecialRights() {
        assertThat(app.sql(
                                """
                                SELECT NOT (rolsuper OR rolbypassrls OR rolcreaterole OR rolcreatedb OR rolreplication)
                                   AND NOT EXISTS (SELECT 1 FROM pg_auth_members WHERE member = r.oid)
                                   AND NOT EXISTS (SELECT 1 FROM pg_class WHERE relowner = r.oid)
                                FROM pg_roles r WHERE rolname = current_user
                                """)
                        .query(Boolean.class)
                        .single())
                .isTrue();
    }

    /** The whole list, so a right that no card asked for is noticed. A card that needs another one adds it here. */
    @Test
    void hasExactlyTheRightsTheCardsNeed() {
        assertThat(TestDatabase.asMigrator()
                        .sql(
                                """
                                WITH ours AS (
                                  SELECT c.oid, c.relname, c.relacl FROM pg_class c
                                  JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public'),
                                granted AS (
                                  SELECT relname AS what, acl.* FROM ours, aclexplode(relacl) acl
                                  UNION ALL
                                  SELECT relname || '.' || attname, acl.* FROM ours
                                  JOIN pg_attribute ON attrelid = ours.oid, aclexplode(attacl) acl)
                                SELECT privilege_type || ' ' || what FROM granted
                                -- 0 is PUBLIC, which means every user.
                                WHERE grantee IN (0, 'dasurvia_app'::regrole)
                                """)
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder(
                        "SELECT organization",
                        "SELECT branch",
                        "SELECT practitioner",
                        "SELECT service",
                        "SELECT client",
                        "SELECT appointment",
                        "INSERT appointment",
                        "INSERT audit_event",
                        "UPDATE practitioner.active",
                        "UPDATE client.full_name");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "ALTER TABLE appointment DISABLE ROW LEVEL SECURITY",
                "ALTER TABLE appointment NO FORCE ROW LEVEL SECURITY",
                "DROP POLICY tenant_isolation ON appointment",
                "DROP TABLE appointment",
                "TRUNCATE audit_event",
                "CREATE TABLE extra (id int)",
                "CREATE TEMP TABLE extra (id int)",
                "SET ROLE dasurvia_migrator",
                "ALTER ROLE dasurvia_app BYPASSRLS",
                "UPDATE audit_event SET action = 'x'",
                "DELETE FROM audit_event",
                "DELETE FROM appointment",
                "UPDATE organization SET name = 'x'",
                "SELECT * FROM flyway_schema_history"
            })
    void isRefused(String sql) {
        assertThatThrownBy(() -> app.sql(sql).update()).satisfies(failure -> assertThat(sqlState(failure))
                .isEqualTo(REFUSED));
    }

    /** Accept when 7, the database's half: with no clinic set there is nothing to see. */
    @ParameterizedTest
    @ValueSource(strings = {"organization", "branch", "practitioner", "service", "client", "appointment"})
    void seesNothingWithoutAClinic(String table) {
        assertThat(TestDatabase.asMigrator().sql("SELECT count(*) FROM " + table).query(Long.class).single())
                .as("rows that are really there")
                .isPositive();
        assertThat(app.sql("SELECT count(*) FROM " + table).query(Long.class).single()).isZero();
    }

    @Test
    void seesOnlyTheClinicThatIsSet() {
        assertThat(inClinic(mine.id(), () -> app.sql("SELECT DISTINCT organization_id FROM client")
                        .query(UUID.class)
                        .list()))
                .containsExactly(mine.id());
        assertThat(inClinic(mine.id(), () -> app.sql("SELECT id FROM organization").query(UUID.class).list()))
                .containsExactly(mine.id());
    }

    @Test
    void cannotWriteForAnotherClinic() {
        assertThatThrownBy(() -> inClinic(mine.id(), () -> insertAppointment(app, other.id(), other, other.clients().getFirst())))
                .satisfies(failure -> assertThat(sqlState(failure)).isEqualTo(REFUSED));
    }

    @Test
    void cannotBookAnotherClinicsClient() {
        assertThatThrownBy(() -> inClinic(mine.id(), () -> insertAppointment(app, mine.id(), mine, other.clients().getFirst())))
                .satisfies(failure -> assertThat(sqlState(failure)).isEqualTo("23503"));
    }

    private static int insertAppointment(JdbcClient user, UUID clinic, TestClinic from, UUID client) {
        return user.sql(
                        """
                        INSERT INTO appointment (organization_id, id, branch_id, practitioner_id, client_id, service_id,
                            service_name, request_key, request_fingerprint, starts_at, ends_at)
                        VALUES (?, gen_random_uuid(), ?, ?, ?, ?, 'Therapy', gen_random_uuid(), repeat('0', 64),
                            '2027-01-04 09:00+08', '2027-01-04 10:00+08')
                        """)
                .params(clinic, from.branch(), from.ana(), client, from.therapy())
                .update();
    }

    private static <T> T inClinic(UUID clinic, java.util.function.Supplier<T> work) {
        return new TransactionTemplate(new DataSourceTransactionManager(pool)).execute(_ -> {
            app.sql("SELECT set_config('app.organization_id', ?, true)")
                    .param(clinic.toString())
                    .query(String.class)
                    .single();
            return work.get();
        });
    }

    private static String sqlState(Throwable failure) {
        for (var cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                return sql.getSQLState();
            }
        }
        return "no SQL error: " + failure;
    }
}
