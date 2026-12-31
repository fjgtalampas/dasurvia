package io.github.fjgtalampas.dasurvia.scheduling;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

/** A planned visit. The service name is kept as it was when the visit was booked. */
public record Appointment(
        UUID id,
        UUID clientId,
        String clientName,
        UUID practitionerId,
        String practitionerName,
        UUID serviceId,
        String serviceName,
        Instant startsAt,
        Instant endsAt,
        ZoneId branchTimeZone,
        String status,
        int version) {}
