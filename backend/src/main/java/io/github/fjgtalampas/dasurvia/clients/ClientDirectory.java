package io.github.fjgtalampas.dasurvia.clients;

import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Reads the clinic's clients. The caller has already opened the clinic's transaction. */
@Component
public class ClientDirectory {

    public record Client(UUID id, String fullName) {}

    private final ClinicDatabase database;

    ClientDirectory(ClinicDatabase database) {
        this.database = database;
    }

    /** Enough for the sample clinics. US-004 replaces it with a search that returns 20 at a time. */
    public List<Client> all() {
        return database.sql("SELECT id, full_name FROM client WHERE organization_id = :clinicId ORDER BY full_name, id")
                .query((row, _) -> new Client(row.getObject("id", UUID.class), row.getString("full_name")))
                .list();
    }
}
