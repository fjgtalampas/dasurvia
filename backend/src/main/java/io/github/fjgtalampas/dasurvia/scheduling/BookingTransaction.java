package io.github.fjgtalampas.dasurvia.scheduling;

import io.github.fjgtalampas.dasurvia.audit.Actor;
import io.github.fjgtalampas.dasurvia.audit.AuditLog;
import io.github.fjgtalampas.dasurvia.clinic.ClinicDirectory;
import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import io.github.fjgtalampas.dasurvia.database.UuidV7;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Booked;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Invalid;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Reason;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Refused;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** The steps of one booking. The caller has already opened the clinic's transaction. */
@Component
class BookingTransaction {

    private final ClinicDatabase database;
    private final ClinicDirectory clinic;
    private final AuditLog audit;
    private final Clock clock;

    BookingTransaction(ClinicDatabase database, ClinicDirectory clinic, AuditLog audit, Clock clock) {
        this.database = database;
        this.clinic = clinic;
        this.audit = audit;
        this.clock = clock;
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
        var branch = clinic.branch(request.branchId());
        if (branch.isEmpty()) {
            return new Refused(Reason.UNKNOWN_BRANCH);
        }
        var serviceName = nameOfActiveService(request.serviceId());
        if (serviceName.isEmpty()) {
            return new Refused(Reason.UNKNOWN_SERVICE);
        }

        // Also after looking for an earlier booking: a retry just after midnight must still find yesterday's.
        var timeZone = branch.get().timeZone();
        var brokenRules = BookingRules.check(request.startsAt(), request.length(), timeZone, clock.instant());
        if (!brokenRules.isEmpty()) {
            return new Invalid(brokenRules);
        }

        var appointment = insert(actor, request, serviceName.get(), timeZone);
        audit.appointmentBooked(
                actor, appointment.id(), appointment.startsAt(), appointment.endsAt(), request.requestKey());
        return new Booked(appointment, true);
    }

    /** What this request key already led to, as it is now. */
    Optional<BookingResult> findEarlier(Actor actor, BookingRequest request) {
        return database.sql("SELECT a.request_fingerprint, " + AppointmentRows.COLUMNS + " FROM appointment a "
                        + AppointmentRows.NAMES
                        + " WHERE a.organization_id = :clinicId AND a.request_key = :requestKey")
                .param("requestKey", request.requestKey())
                .<BookingResult>query((row, number) -> row.getString("request_fingerprint").equals(request.fingerprint(actor))
                        ? new Booked(AppointmentRows.read(row, number), false)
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

    private Optional<String> nameOfActiveService(UUID id) {
        return database.sql("SELECT name FROM service WHERE organization_id = :clinicId AND id = :id AND active")
                .param("id", id)
                .query(String.class)
                .optional();
    }

    private Appointment insert(Actor actor, BookingRequest request, String serviceName, ZoneId timeZone) {
        var startsAt = request.startsAt().atZone(timeZone).toInstant();
        return database.sql(
                        """
                        WITH a AS (
                          INSERT INTO appointment (organization_id, id, branch_id, practitioner_id, client_id, service_id,
                            service_name, request_key, request_fingerprint, starts_at, ends_at)
                          VALUES (:clinicId, :id, :branchId, :practitionerId, :clientId, :serviceId,
                            :serviceName, :requestKey, :fingerprint, :startsAt, :endsAt)
                          RETURNING *)
                        SELECT
                        """
                                + AppointmentRows.COLUMNS + " FROM a " + AppointmentRows.NAMES)
                .param("id", UuidV7.next())
                .param("branchId", request.branchId())
                .param("practitionerId", request.practitionerId())
                .param("clientId", request.clientId())
                .param("serviceId", request.serviceId())
                .param("serviceName", serviceName)
                .param("requestKey", request.requestKey())
                .param("fingerprint", request.fingerprint(actor))
                .param("startsAt", startsAt.atOffset(ZoneOffset.UTC))
                .param("endsAt", startsAt.plus(request.length()).atOffset(ZoneOffset.UTC))
                .query(AppointmentRows::read)
                .single();
    }
}
