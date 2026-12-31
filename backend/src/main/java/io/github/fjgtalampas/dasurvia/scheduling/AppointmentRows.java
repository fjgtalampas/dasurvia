package io.github.fjgtalampas.dasurvia.scheduling;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Turns rows into appointments. The query calls its appointments {@code a}. */
final class AppointmentRows {

    static final String COLUMNS =
            """
             a.id, a.client_id, c.full_name AS client_name, a.practitioner_id, p.name AS practitioner_name,
             a.service_id, a.service_name, a.starts_at, a.ends_at, b.time_zone, a.status, a.version
            """;

    static final String NAMES =
            """
             JOIN client c       ON c.organization_id = a.organization_id AND c.id = a.client_id
             JOIN practitioner p ON p.organization_id = a.organization_id AND p.id = a.practitioner_id
             JOIN branch b       ON b.organization_id = a.organization_id AND b.id = a.branch_id
            """;

    private AppointmentRows() {}

    static Appointment read(ResultSet row, int rowNumber) throws SQLException {
        return new Appointment(
                row.getObject("id", UUID.class),
                row.getObject("client_id", UUID.class),
                row.getString("client_name"),
                row.getObject("practitioner_id", UUID.class),
                row.getString("practitioner_name"),
                row.getObject("service_id", UUID.class),
                row.getString("service_name"),
                row.getObject("starts_at", OffsetDateTime.class).toInstant(),
                row.getObject("ends_at", OffsetDateTime.class).toInstant(),
                ZoneId.of(row.getString("time_zone")),
                row.getString("status"),
                row.getInt("version"));
    }
}
