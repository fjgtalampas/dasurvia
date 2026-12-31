package io.github.fjgtalampas.dasurvia.scheduling;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** The JSON of the booking endpoints, as described in api/openapi.yaml. */
final class BookingApi {

    private BookingApi() {}

    record Named(UUID id, String name) {}

    record BranchChoice(UUID id, String name, ZoneId timeZone, LocalDate today, LocalDate lastBookableDate) {}

    record ServiceChoice(UUID id, String name, int usualMinutes) {}

    record BookingOptions(
            String clinicName,
            List<BranchChoice> branches,
            List<Named> practitioners,
            List<ServiceChoice> services,
            List<Named> clients) {}

    record BookingInput(
            UUID branchId,
            UUID practitionerId,
            UUID clientId,
            UUID serviceId,
            LocalDate date,
            LocalTime startTime,
            Integer lengthMinutes) {

        BookingRequest withKey(UUID requestKey) {
            return new BookingRequest(
                    requestKey,
                    branchId,
                    practitionerId,
                    clientId,
                    serviceId,
                    LocalDateTime.of(date, startTime),
                    Duration.ofMinutes(lengthMinutes));
        }
    }

    record DayList(LocalDate date, List<AppointmentView> appointments) {}

    record AppointmentView(
            UUID id,
            OffsetDateTime startsAt,
            OffsetDateTime endsAt,
            Named client,
            Named practitioner,
            Named service,
            String status,
            int version) {

        static AppointmentView of(Appointment appointment) {
            return new AppointmentView(
                    appointment.id(),
                    atBranch(appointment.startsAt(), appointment.branchTimeZone()),
                    atBranch(appointment.endsAt(), appointment.branchTimeZone()),
                    new Named(appointment.clientId(), appointment.clientName()),
                    new Named(appointment.practitionerId(), appointment.practitionerName()),
                    new Named(appointment.serviceId(), appointment.serviceName()),
                    appointment.status(),
                    appointment.version());
        }

        private static OffsetDateTime atBranch(Instant instant, ZoneId timeZone) {
            return instant.atZone(timeZone).toOffsetDateTime();
        }
    }
}
