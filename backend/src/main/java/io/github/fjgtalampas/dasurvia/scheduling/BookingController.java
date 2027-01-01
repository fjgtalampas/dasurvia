package io.github.fjgtalampas.dasurvia.scheduling;

import io.github.fjgtalampas.dasurvia.audit.Actor;
import io.github.fjgtalampas.dasurvia.clients.ClientDirectory;
import io.github.fjgtalampas.dasurvia.clinic.ClinicDirectory;
import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import io.github.fjgtalampas.dasurvia.identity.ClinicAccess;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.AppointmentView;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.BookingInput;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.BookingOptions;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.BranchChoice;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.DayList;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.Named;
import io.github.fjgtalampas.dasurvia.scheduling.BookingApi.ServiceChoice;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Booked;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Invalid;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Reason;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Refused;
import io.github.fjgtalampas.dasurvia.web.ApiProblem;
import io.github.fjgtalampas.dasurvia.web.ApiProblem.FieldError;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// "produces" refuses a request that doesn't accept JSON before it runs. Otherwise it would book, then answer 406.
@RestController
@RequestMapping(path = "/api/v1/orgs/{slug}", produces = MediaType.APPLICATION_JSON_VALUE)
class BookingController {

    private final ClinicAccess access;
    private final ClinicDatabase database;
    private final ClinicDirectory clinic;
    private final ClientDirectory clients;
    private final DaySchedule schedule;
    private final BookingService bookings;
    private final Clock clock;

    BookingController(
            ClinicAccess access,
            ClinicDatabase database,
            ClinicDirectory clinic,
            ClientDirectory clients,
            DaySchedule schedule,
            BookingService bookings,
            Clock clock) {
        this.access = access;
        this.database = database;
        this.clinic = clinic;
        this.clients = clients;
        this.schedule = schedule;
        this.bookings = bookings;
        this.clock = clock;
    }

    @GetMapping("/booking-options")
    BookingOptions options(@PathVariable String slug) {
        var user = access.enter(slug);
        return database.inClinic(
                user.clinicId(),
                () -> new BookingOptions(
                        clinic.clinicName().orElseThrow(ApiProblem::notFound),
                        clinic.branches().stream().map(this::choice).toList(),
                        clinic.practitioners().stream()
                                .map(who -> new Named(who.id(), who.name()))
                                .toList(),
                        clinic.services().stream()
                                .map(service -> new ServiceChoice(service.id(), service.name(), service.usualMinutes()))
                                .toList(),
                        clients.all().stream()
                                .map(client -> new Named(client.id(), client.fullName()))
                                .toList()));
    }

    @GetMapping("/appointments")
    DayList day(
            @PathVariable String slug,
            @RequestParam UUID branch,
            @RequestParam @DateTimeFormat(iso = ISO.DATE) LocalDate date) {
        var user = access.enter(slug);
        // The database can't store the years Java can, so stop here instead of failing there.
        if (date.getYear() < 1900 || date.getYear() > 2999) {
            throw ApiProblem.invalid(new FieldError("date", "missing_or_malformed"));
        }
        return database.inClinic(user.clinicId(), () -> {
            var found = clinic.branch(branch).orElseThrow(() -> notFound("branch"));
            return new DayList(
                    date, schedule.of(found, date).stream().map(AppointmentView::of).toList());
        });
    }

    @PostMapping("/appointments")
    ResponseEntity<AppointmentView> book(
            @PathVariable String slug,
            @RequestHeader("Idempotency-Key") UUID requestKey,
            @RequestBody BookingInput input) {
        var user = access.enter(slug);
        return switch (bookings.book(user.clinicId(), Actor.member(user.userId()), input.withKey(requestKey))) {
            case Booked(var appointment, var created) ->
                ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
                        .body(AppointmentView.of(appointment));
            case Refused(var reason) -> throw problem(reason);
            case Invalid(var rules) -> throw problem(rules);
        };
    }

    private BranchChoice choice(ClinicDirectory.Branch branch) {
        var today = LocalDate.ofInstant(clock.instant(), branch.timeZone());
        return new BranchChoice(
                branch.id(), branch.name(), branch.timeZone(), today, BookingRules.lastBookableDate(today));
    }

    private static ApiProblem problem(Reason reason) {
        return switch (reason) {
            case SLOT_TAKEN ->
                new ApiProblem(
                        HttpStatus.CONFLICT, "slot_taken", "The practitioner already has a visit at that time.");
            case CLIENT_BUSY ->
                new ApiProblem(HttpStatus.CONFLICT, "client_busy", "The client already has a visit at that time.");
            case KEY_REUSED ->
                new ApiProblem(
                        HttpStatus.UNPROCESSABLE_CONTENT,
                        "key_reused",
                        "This request key was already used for a different booking.");
            case UNKNOWN_BRANCH -> notFound("branchId");
            case UNKNOWN_PRACTITIONER -> notFound("practitionerId");
            case UNKNOWN_CLIENT -> notFound("clientId");
            case UNKNOWN_SERVICE -> notFound("serviceId");
        };
    }

    private static ApiProblem problem(List<BrokenRule> rules) {
        return ApiProblem.invalid(rules.stream()
                .map(rule -> new FieldError(fieldOf(rule), rule.name().toLowerCase(Locale.ROOT)))
                .toArray(FieldError[]::new));
    }

    private static String fieldOf(BrokenRule rule) {
        return switch (rule) {
            case DAY_TOO_EARLY, DAY_TOO_LATE -> "date";
            case START_NOT_ON_HALF_HOUR, TIME_DOES_NOT_EXIST -> "startTime";
            case LENGTH_NOT_ALLOWED, PAST_MIDNIGHT -> "lengthMinutes";
        };
    }

    private static ApiProblem notFound(String field) {
        return ApiProblem.notFound(new FieldError(field, "not_found"));
    }
}
