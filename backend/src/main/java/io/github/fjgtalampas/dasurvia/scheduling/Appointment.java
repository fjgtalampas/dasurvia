package io.github.fjgtalampas.dasurvia.scheduling;

import java.time.Instant;
import java.util.UUID;

/** A planned visit. The service name is kept as it was when the visit was booked. */
public record Appointment(
        UUID id,
        UUID branchId,
        UUID practitionerId,
        UUID clientId,
        UUID serviceId,
        String serviceName,
        Instant startsAt,
        Instant endsAt,
        String status,
        int version) {}
