package io.github.fjgtalampas.dasurvia;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;

/** A new made-up clinic for one test, so that tests never share rows. */
public record TestClinic(
        UUID id, UUID branch, UUID ana, UUID ben, UUID therapy, List<UUID> clients) {

    public static TestClinic create() {
        return create(TestDatabase.asMigrator());
    }

    public static TestClinic create(JdbcClient migrator) {
        var clinic = UUID.randomUUID();
        migrator.sql("INSERT INTO organization (id, slug, name) VALUES (?, ?, 'Test clinic')")
                .params(clinic, "test-" + clinic)
                .update();
        var branch = UUID.randomUUID();
        migrator.sql("INSERT INTO branch (organization_id, id, name, time_zone) VALUES (?, ?, 'Main', 'Asia/Manila')")
                .params(clinic, branch)
                .update();
        var service = UUID.randomUUID();
        migrator.sql("INSERT INTO service (organization_id, id, name, usual_minutes) VALUES (?, ?, 'Therapy', 60)")
                .params(clinic, service)
                .update();
        var clients = IntStream.rangeClosed(1, 20)
                .mapToObj(number -> person(migrator, "client", "full_name", clinic, "Client " + number))
                .toList();
        return new TestClinic(
                clinic,
                branch,
                person(migrator, "practitioner", "name", clinic, "Ana"),
                person(migrator, "practitioner", "name", clinic, "Ben"),
                service,
                clients);
    }

    private static UUID person(JdbcClient migrator, String table, String nameColumn, UUID clinic, String name) {
        var id = UUID.randomUUID();
        migrator.sql("INSERT INTO " + table + " (organization_id, id, " + nameColumn + ") VALUES (?, ?, ?)")
                .params(clinic, id, name)
                .update();
        return id;
    }

    public String slug() {
        return "test-" + id;
    }

    public long appointments() {
        return count("appointment");
    }

    public long historyRecords() {
        return count("audit_event");
    }

    private long count(String table) {
        return TestDatabase.asMigrator()
                .sql("SELECT count(*) FROM " + table + " WHERE organization_id = ?")
                .param(id)
                .query(Long.class)
                .single();
    }
}
