package io.github.fjgtalampas.dasurvia.audit;

import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import io.github.fjgtalampas.dasurvia.database.UuidV7;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Writes history in the caller's transaction, so a change and its record are saved together or not at all (INV-05). */
@Component
public class AuditLog {

    private final ClinicDatabase database;
    private final Clock clock;

    AuditLog(ClinicDatabase database, Clock clock) {
        this.database = database;
        this.clock = clock;
    }

    public void appointmentBooked(Actor actor, UUID appointmentId, Instant startsAt, Instant endsAt, UUID requestKey) {
        database.sql(
                        """
                        INSERT INTO audit_event (organization_id, id, occurred_at, actor_type, actor_id, action,
                            appointment_id, new_starts_at, new_ends_at, new_status, request_key)
                        VALUES (:clinicId, :id, :occurredAt, :actorType, :actorId, 'APPOINTMENT_BOOKED',
                            :appointmentId, :startsAt, :endsAt, 'BOOKED', :requestKey)
                        """)
                .param("id", UuidV7.next())
                .param("occurredAt", clock.instant().atOffset(ZoneOffset.UTC))
                .param("actorType", actor.type().name())
                .param("actorId", actor.id())
                .param("appointmentId", appointmentId)
                .param("startsAt", startsAt.atOffset(ZoneOffset.UTC))
                .param("endsAt", endsAt.atOffset(ZoneOffset.UTC))
                .param("requestKey", requestKey)
                .update();
    }
}
