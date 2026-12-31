package io.github.fjgtalampas.dasurvia.scheduling;

import io.github.fjgtalampas.dasurvia.audit.Actor;
import io.github.fjgtalampas.dasurvia.audit.AuditLog;
import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import io.github.fjgtalampas.dasurvia.database.UuidV7;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Booked;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Reason;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Refused;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The steps of one booking. The caller has already opened the clinic's transaction. */
@Component
class BookingTransaction {

    private static final String COLUMNS =
            "id, branch_id, practitioner_id, client_id, service_id, service_name, starts_at, ends_at, status, version";

    private final ClinicDatabase database;
    private final AuditLog audit;

    BookingTransaction(ClinicDatabase database, AuditLog audit) {
        this.database = database;
        this.audit = audit;
    }

    BookingResult book(Actor actor, BookingRequest request) {
        // Lock order (section 7.4): practitioner, then client. Always the same, so two bookings can't block each other.
        var practitionerIsActive = lockPractitioner(request.practitionerId());
        var clientExists = lockClient(request.clientId());

        // Only after locking. A twin of this request may have been saved while this one waited.
        var earlier = findEarlier(actor, request);
        if (earlier.isPresent()) {
            return earlier.get();
        }

        if (!practitionerIsActive) {
            return new Refused(Reason.UNKNOWN_PRACTITIONER);
        }
        if (!clientExists) {
            return new Refused(Reason.UNKNOWN_CLIENT);
        }
        if (!branchExists(request.branchId())) {
            return new Refused(Reason.UNKNOWN_BRANCH);
        }
        var serviceName = nameOfActiveService(request.serviceId());
        if (serviceName.isEmpty()) {
            return new Refused(Reason.UNKNOWN_SERVICE);
        }

        var appointment = insert(actor, request, serviceName.get());
        audit.appointmentBooked(
                actor, appointment.id(), appointment.startsAt(), appointment.endsAt(), request.requestKey());
        return new Booked(appointment, true);
    }

    /** What this request key already led to, as it is now. */
    Optional<BookingResult> findEarlier(Actor actor, BookingRequest request) {
        return database.sql("SELECT request_fingerprint, " + COLUMNS
                        + " FROM appointment WHERE organization_id = :clinicId AND request_key = :requestKey")
                .param("requestKey", request.requestKey())
                .<BookingResult>query((row, _) -> row.getString("request_fingerprint").equals(request.fingerprint(actor))
                        ? new Booked(appointment(row), false)
                        : new Refused(Reason.KEY_REUSED))
                .optional();
    }

    private boolean lockPractitioner(UUID id) {
        return database.sql(
                        "SELECT active FROM practitioner WHERE organization_id = :clinicId AND id = :id FOR UPDATE")
                .param("id", id)
                .query(Boolean.class)
                .optional()
                .orElse(false);
    }

    private boolean lockClient(UUID id) {
        return database.sql("SELECT id FROM client WHERE organization_id = :clinicId AND id = :id FOR UPDATE")
                .param("id", id)
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    private boolean branchExists(UUID id) {
        return database.sql("SELECT id FROM branch WHERE organization_id = :clinicId AND id = :id")
                .param("id", id)
                .query(UUID.class)
                .optional()
                .isPresent();
    }

    private Optional<String> nameOfActiveService(UUID id) {
        return database.sql("SELECT name FROM service WHERE organization_id = :clinicId AND id = :id AND active")
                .param("id", id)
                .query(String.class)
                .optional();
    }

    private Appointment insert(Actor actor, BookingRequest request, String serviceName) {
        return database.sql(
                        """
                        INSERT INTO appointment (organization_id, id, branch_id, practitioner_id, client_id, service_id,
                            service_name, request_key, request_fingerprint, starts_at, ends_at)
                        VALUES (:clinicId, :id, :branchId, :practitionerId, :clientId, :serviceId,
                            :serviceName, :requestKey, :fingerprint, :startsAt, :endsAt)
                        RETURNING
                        """
                                + COLUMNS)
                .param("id", UuidV7.next())
                .param("branchId", request.branchId())
                .param("practitionerId", request.practitionerId())
                .param("clientId", request.clientId())
                .param("serviceId", request.serviceId())
                .param("serviceName", serviceName)
                .param("requestKey", request.requestKey())
                .param("fingerprint", request.fingerprint(actor))
                .param("startsAt", request.startsAt().atOffset(ZoneOffset.UTC))
                .param("endsAt", request.endsAt().atOffset(ZoneOffset.UTC))
                .query((row, _) -> appointment(row))
                .single();
    }

    private static Appointment appointment(ResultSet row) throws SQLException {
        return new Appointment(
                row.getObject("id", UUID.class),
                row.getObject("branch_id", UUID.class),
                row.getObject("practitioner_id", UUID.class),
                row.getObject("client_id", UUID.class),
                row.getObject("service_id", UUID.class),
                row.getString("service_name"),
                row.getObject("starts_at", OffsetDateTime.class).toInstant(),
                row.getObject("ends_at", OffsetDateTime.class).toInstant(),
                row.getString("status"),
                row.getInt("version"));
    }
}
