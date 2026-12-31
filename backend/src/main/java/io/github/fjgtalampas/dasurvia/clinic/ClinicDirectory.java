package io.github.fjgtalampas.dasurvia.clinic;

import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Reads how the clinic is set up. The caller has already opened the clinic's transaction. */
@Component
public class ClinicDirectory {

    public record Branch(UUID id, String name, ZoneId timeZone) {}

    public record Practitioner(UUID id, String name) {}

    public record Service(UUID id, String name, int usualMinutes) {}

    private final ClinicDatabase database;

    ClinicDirectory(ClinicDatabase database) {
        this.database = database;
    }

    public Optional<String> clinicName() {
        return database.sql("SELECT name FROM organization WHERE id = :clinicId")
                .query(String.class)
                .optional();
    }

    public List<Branch> branches() {
        return database.sql(
                        "SELECT id, name, time_zone FROM branch WHERE organization_id = :clinicId ORDER BY name, id")
                .query((row, _) -> new Branch(
                        row.getObject("id", UUID.class), row.getString("name"), ZoneId.of(row.getString("time_zone"))))
                .list();
    }

    public Optional<Branch> branch(UUID id) {
        return branches().stream().filter(branch -> branch.id().equals(id)).findFirst();
    }

    /** Only those who can be booked. */
    public List<Practitioner> practitioners() {
        return database.sql(
                        "SELECT id, name FROM practitioner WHERE organization_id = :clinicId AND active ORDER BY name, id")
                .query((row, _) -> new Practitioner(row.getObject("id", UUID.class), row.getString("name")))
                .list();
    }

    /** Only those that can be booked. */
    public List<Service> services() {
        return database.sql(
                        """
                        SELECT id, name, usual_minutes FROM service
                        WHERE organization_id = :clinicId AND active ORDER BY name, id
                        """)
                .query((row, _) -> new Service(
                        row.getObject("id", UUID.class), row.getString("name"), row.getInt("usual_minutes")))
                .list();
    }
}
