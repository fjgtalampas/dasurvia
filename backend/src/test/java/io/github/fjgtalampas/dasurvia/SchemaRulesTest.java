package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** TC-03 (b): reads the database's own catalogue, so a new table or view is covered without a new test. */
class SchemaRulesTest {

    /** Has no clinic data, and the app can't read it. */
    private static final String OUR_TABLES =
            """
            pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE n.nspname = 'public' AND c.relkind IN ('r', 'p') AND c.relname <> 'flyway_schema_history'
            """;

    @Test
    void theTablesOfThisCardExist() {
        assertThat(names("SELECT c.relname FROM " + OUR_TABLES))
                .contains("organization", "branch", "practitioner", "service", "client", "appointment", "audit_event");
    }

    @Test
    void everyTableForcesRowSecurityForReadingAndWriting() {
        assertThat(names("SELECT c.relname FROM " + OUR_TABLES
                        + """
                         AND NOT (c.relrowsecurity AND c.relforcerowsecurity AND EXISTS (
                            SELECT 1 FROM pg_policy p
                            WHERE p.polrelid = c.oid AND p.polcmd = '*'
                              AND pg_get_expr(p.polqual, p.polrelid) LIKE '%NULLIF(current_setting(''app.organization_id''%'
                              AND pg_get_expr(p.polwithcheck, p.polrelid) LIKE '%NULLIF(current_setting(''app.organization_id''%'))
                        """))
                .as("tables without a forced clinic policy")
                .isEmpty();
    }

    /** PostgreSQL joins policies with OR, so a second one could open what the first one closes (section 7.4). */
    @Test
    void noTableHasASecondPolicy() {
        assertThat(names("SELECT polrelid::regclass::text FROM pg_policy GROUP BY polrelid HAVING count(*) > 1"))
                .isEmpty();
    }

    @Test
    void everyViewUsesTheReadersRights() {
        assertThat(names(
                        """
                        SELECT c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public'
                          AND (c.relkind = 'm'
                            OR c.relkind = 'v' AND NOT coalesce(c.reloptions, '{}') @> ARRAY['security_invoker=true'])
                        """))
                .as("views without security_invoker, or stored views, which can't have it")
                .isEmpty();
    }

    @Test
    void noFunctionRunsWithItsOwnersRights() {
        assertThat(names(
                        """
                        SELECT p.proname FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace
                        WHERE n.nspname = 'public' AND p.prosecdef
                        """))
                .isEmpty();
    }

    /** These checks ignore row security, so without the clinic an error could reveal another clinic's data. */
    @Test
    void everyKeyIncludesTheClinic() {
        assertThat(names(
                        """
                        SELECT con.conname FROM pg_constraint con
                        JOIN pg_class c ON c.oid = con.conrelid JOIN pg_namespace n ON n.oid = c.relnamespace
                        WHERE n.nspname = 'public' AND con.contype IN ('p', 'u', 'x', 'f')
                          AND c.relname NOT IN ('organization', 'flyway_schema_history')
                          AND NOT EXISTS (
                            SELECT 1 FROM pg_attribute a
                            WHERE a.attrelid = c.oid AND a.attnum = ANY (con.conkey) AND a.attname = 'organization_id')
                        """))
                .isEmpty();
    }

    private static List<String> names(String sql) {
        return TestDatabase.asMigrator().sql(sql).query(String.class).list();
    }
}
