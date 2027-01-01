package io.github.fjgtalampas.dasurvia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.fjgtalampas.dasurvia.database.ClinicDatabase;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Instant;
import java.time.LocalDate;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** "Accept when", through the real server and the real database. Every answer is also checked against the contract. */
@Timeout(60)
@Import(TestClock.Config.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class BookingApiTest {

    private static final String APPOINTMENTS = "/api/v1/orgs/{slug}/appointments";
    private static final String OPTIONS = "/api/v1/orgs/{slug}/booking-options";
    private static final JsonMapper JSON = new JsonMapper();
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final UUID USER = UUID.randomUUID();
    private static final TestClinic MINE = TestClinic.create();
    private static final TestClinic OTHER = TestClinic.create();
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);

    /** Each test books on its own day, with a free day after it. */
    private static int daysUsed;

    @LocalServerPort
    private int port;

    @Autowired
    private TestClock clock;

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Autowired
    private ClinicDatabase database;

    private String day;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry properties) {
        TestDatabase.useIn(properties);
        properties.add("dasurvia.temporary-user.id", () -> USER);
        properties.add("dasurvia.temporary-user.clinic-id", MINE::id);
        properties.add("dasurvia.temporary-user.clinic-slug", MINE::slug);
    }

    @AfterAll
    static void disconnect() {
        HTTP.close();
    }

    @BeforeEach
    void nextDay() {
        clock.set(TestClock.START);
        day = MONDAY.plusDays(2 * daysUsed++).toString();
    }

    // Accept when 1

    @Test
    void aBookingAppearsInTheDaysList() {
        var usualLength = get(OPTIONS, "").body().at("/services/0/usualMinutes").asInt();
        assertThat(usualLength).isEqualTo(60);

        var booked = book(booking("09:00", usualLength));

        assertThat(booked.status()).isEqualTo(201);
        assertThat(dayList()).hasSize(1).first().satisfies(visit -> {
            assertThat(visit).isEqualTo(booked.body());
            assertThat(visit.at("/startsAt").asString()).isEqualTo(day + "T09:00:00+08:00");
            assertThat(visit.at("/endsAt").asString()).isEqualTo(day + "T10:00:00+08:00");
            assertThat(visit.at("/client/name").asString()).isEqualTo("Client 1");
            assertThat(visit.at("/practitioner/name").asString()).isEqualTo("Ana");
            assertThat(visit.at("/service/name").asString()).isEqualTo("Therapy");
            assertThat(visit.at("/status").asString()).isEqualTo("BOOKED");
        });
    }

    @Test
    void aLongerVisitKeepsItsOwnLength() {
        assertThat(book(booking("09:00", 90)).body().at("/endsAt").asString()).isEqualTo(day + "T10:30:00+08:00");
    }

    @Test
    void theListIsInOrderAndHoldsOnlyThatDay() {
        book(booking("23:30", 30).with("clientId", MINE.clients().get(1)));
        book(booking("00:00", 30).with("clientId", MINE.clients().get(2)));
        book(booking("13:00", 30).with("clientId", MINE.clients().get(3)));

        assertThat(dayList()).extracting(visit -> visit.at("/startsAt").asString().substring(11, 16))
                .containsExactly("00:00", "13:00", "23:30");
        // The next day starts at midnight, and that visit belongs to it alone.
        var nextDay = LocalDate.parse(day).plusDays(1).toString();
        book(booking("00:00", 30).with("date", nextDay).with("clientId", MINE.clients().get(4)));
        assertThat(dayList()).hasSize(3);
        assertThat(get(APPOINTMENTS, "?branch=" + MINE.branch() + "&date=" + nextDay).body().at("/appointments")).hasSize(1);
    }

    // Accept when 2, 3 and 4

    @Test
    void anOverlapIsRefusedAndTheMessageSaysWhy() {
        book(booking("09:00", 60));

        assertProblem(book(booking("09:30", 60).with("clientId", MINE.clients().get(1))), 409, "slot_taken");
        assertThat(book(booking("10:00", 60).with("clientId", MINE.clients().get(1))).status()).isEqualTo(201);
        assertProblem(
                book(booking("09:30", 60).with("practitionerId", MINE.ben())), 409, "client_busy");
        assertThat(dayList()).hasSize(2);
    }

    // Accept when 5

    @Test
    void ofTwentyRequestsForOneSlotOneSucceedsAndNineteenGet409() throws Exception {
        var answers = atOnce(number -> booking("09:00", 60).with("clientId", MINE.clients().get(number)));

        assertThat(answers).extracting(Answer::status).filteredOn(status -> status == 201).hasSize(1);
        assertThat(answers).extracting(Answer::status).filteredOn(status -> status == 409).hasSize(19);
        assertThat(dayList()).hasSize(1);
    }

    // Accept when 6 and 8

    @Test
    void twentyIdenticalRequestsAllGetTheOneAppointment() throws Exception {
        var historyBefore = MINE.historyRecords();
        var same = booking("09:00", 60);

        var answers = atOnce(_ -> same);

        assertThat(answers).extracting(Answer::status).containsOnly(200, 201);
        assertThat(answers).extracting(Answer::status).filteredOn(status -> status == 201).hasSize(1);
        assertThat(answers).extracting(answer -> answer.body().at("/id").asString()).containsOnly(
                dayList().getFirst().at("/id").asString());
        assertProblem(book(same.with("lengthMinutes", 90)), 422, "key_reused");
        assertThat(MINE.historyRecords()).isEqualTo(historyBefore + 1);
    }

    @Test
    void historyNamesTheSignedInUser() {
        var id = book(booking("09:00", 60)).body().at("/id").asString();

        assertThat(TestDatabase.asMigrator()
                        .sql("SELECT actor_id, occurred_at FROM audit_event WHERE appointment_id = ?::uuid")
                        .param(id)
                        .query()
                        .singleRow())
                .containsEntry("actor_id", USER)
                .containsEntry("occurred_at", java.sql.Timestamp.from(TestClock.START));
    }

    /** TC-12: the answer was lost just before midnight, and the page asks again just after it. */
    @Test
    void aRetryTheNextDayStillFindsTheAppointment() {
        clock.set(Instant.parse("2027-06-30T15:59:00Z"));
        var request = booking("23:30", 30).with("date", "2027-06-30");
        var first = book(request);
        assertThat(first.status()).isEqualTo(201);

        clock.set(Instant.parse("2027-06-30T16:01:00Z"));

        assertThat(book(request)).isEqualTo(new Answer(200, first.body()));
        assertThat(errors(book(request.newKey()))).containsExactly("date day_too_early");
    }

    // Accept when 7

    @Test
    void anotherClinicLooksLikeOneThatDoesNotExist() {
        for (var slug : List.of(OTHER.slug(), "no-such-clinic")) {
            for (var answer : List.of(
                    send("GET", OPTIONS, slug, "", null, null),
                    send("GET", APPOINTMENTS, slug, "?branch=" + OTHER.branch() + "&date=" + day, null, null),
                    send("POST", APPOINTMENTS, slug, "", UUID.randomUUID().toString(), booking("09:00", 60).json()))) {
                assertProblem(answer, 404, "not_found");
                assertThat(answer.body().at("/detail").asString()).doesNotContain(slug);
            }
        }
    }

    @Test
    void anotherClinicsIdsAreNotFoundAndNeverAnEmptyDay() {
        assertProblem(get(APPOINTMENTS, "?branch=" + OTHER.branch() + "&date=" + day), 404, "not_found");
        for (var foreign : Map.of(
                        "branchId", OTHER.branch(),
                        "practitionerId", OTHER.ana(),
                        "clientId", OTHER.clients().getFirst(),
                        "serviceId", OTHER.therapy())
                .entrySet()) {
            var answer = book(booking("09:00", 60).with(foreign.getKey(), foreign.getValue()));
            assertProblem(answer, 404, "not_found");
            assertThat(errors(answer)).containsExactly(foreign.getKey() + " not_found");
        }
        assertThat(dayList()).isEmpty();
    }

    // Accept when 10

    @ParameterizedTest
    @CsvSource({
        "09:07, 60, startTime start_not_on_half_hour",
        "23:30, 60, lengthMinutes past_midnight",
        "09:00, 62, lengthMinutes length_not_allowed",
        "09:00, 0, lengthMinutes length_not_allowed"
    })
    void aVisitThatBreaksARuleIsRefusedAndSaysWhich(String time, int minutes, String expected) {
        var answer = book(booking(time, minutes));

        assertProblem(answer, 400, "validation_failed");
        assertThat(errors(answer)).containsExactly(expected);
        assertThat(dayList()).isEmpty();
    }

    @Test
    void theFormOffersOnlyThisClinicsChoicesAndDates() {
        TestDatabase.asMigrator()
                .sql("INSERT INTO practitioner (organization_id, id, name, active) VALUES (?, ?, 'Gone', false)")
                .params(MINE.id(), UUID.randomUUID())
                .update();

        var options = get(OPTIONS, "").body();

        assertThat(options.at("/clinicName").asString()).isEqualTo("Test clinic");
        assertThat(options.at("/branches")).hasSize(1);
        assertThat(options.at("/branches/0/today").asString()).isEqualTo("2026-12-31");
        assertThat(options.at("/branches/0/lastBookableDate").asString()).isEqualTo("2027-12-31");
        assertThat(options.at("/practitioners")).extracting(who -> who.at("/name").asString()).containsExactly("Ana", "Ben");
        assertThat(options.at("/clients")).hasSize(20);
    }

    // Malformed requests

    @ParameterizedTest
    @CsvSource({
        "practitionerId, not-an-id", "date, 2027-02-30", "date, tomorrow", "startTime, 25:00", "startTime, 9 AM",
        "lengthMinutes, 45.5", "lengthMinutes, long", "clientId, ", "startTime, ", "lengthMinutes, "
    })
    void aMissingOrMalformedFieldIsNamedButNotRepeated(String field, String value) {
        var body = booking("09:00", 60).fields();
        if (value == null) {
            body.remove(field);
        } else if (value.equals("45.5")) {
            body.put(field, 45.5);
        } else {
            body.put(field, value);
        }

        var answer = send("POST", APPOINTMENTS, MINE.slug(), "", UUID.randomUUID().toString(), JSON.writeValueAsString(body));

        assertProblem(answer, 400, "validation_failed");
        assertThat(errors(answer)).containsExactly(field + " missing_or_malformed");
        if (value != null) {
            assertThat(answer.body().toString()).doesNotContain(value);
        }
    }

    /** The contract wants text for dates and times, and a whole number for the length. Nothing else is guessed. */
    @Test
    void aValueOfTheWrongKindIsRefusedInsteadOfGuessed() {
        for (var wrong : List.<Map.Entry<String, Object>>of(
                Map.entry("date", 20823),
                Map.entry("date", List.of(2027, 4, 4)),
                Map.entry("date", "2027-01-06T23:00:00Z"),
                Map.entry("startTime", List.of(9, 0)),
                Map.entry("startTime", "09:00:00"),
                Map.entry("lengthMinutes", "30"),
                Map.entry("lengthMinutes", true),
                new AbstractMap.SimpleEntry<>("date", null),
                new AbstractMap.SimpleEntry<>("startTime", null))) {
            var body = booking("09:00", 60).with(wrong.getKey(), wrong.getValue()).json();

            var answer = send("POST", APPOINTMENTS, MINE.slug(), "", UUID.randomUUID().toString(), body);

            assertThat(answer.status()).as(wrong.toString()).isEqualTo(400);
            assertThat(errors(answer)).as(wrong.toString()).containsExactly(wrong.getKey() + " missing_or_malformed");
        }
    }

    @Test
    void theRequestKeyIsRequired() {
        for (var key : new String[] {null, "not-a-key"}) {
            var answer = send("POST", APPOINTMENTS, MINE.slug(), "", key, booking("09:00", 60).json());
            assertProblem(answer, 400, "validation_failed");
            assertThat(errors(answer)).containsExactly("Idempotency-Key missing_or_malformed");
        }
    }

    @Test
    void theDaysListNeedsABranchAndARealDate() {
        assertThat(errors(get(APPOINTMENTS, "?date=" + day))).containsExactly("branch missing_or_malformed");
        assertThat(errors(get(APPOINTMENTS, "?branch=" + MINE.branch()))).containsExactly("date missing_or_malformed");
        for (var date : List.of("2027-02-30", "04/01/2027", "%2B999999999-12-31", "-999999999-01-01")) {
            assertThat(errors(get(APPOINTMENTS, "?branch=" + MINE.branch() + "&date=" + date)))
                    .containsExactly("date missing_or_malformed");
        }
    }

    @Test
    void brokenJsonIsRefusedPolitely() {
        for (var body : List.of("", "{", "[]", "null", "{\"branchId\": {}}")) {
            assertProblem(send("POST", APPOINTMENTS, MINE.slug(), "", UUID.randomUUID().toString(), body), 400, "validation_failed");
        }
    }

    /** Section 13.1. PostgreSQL can repeat a whole row in an error, but leaves it out when row security applies. */
    @Test
    void databaseErrorsDoNotRepeatTheRow() {
        assertThatThrownBy(() -> database.inClinic(
                        MINE.id(), () -> database.sql("UPDATE client SET full_name = ''").update()))
                .hasStackTraceContaining("client_full_name_check")
                .satisfies(failure -> assertThat(stackTrace(failure)).doesNotContain("Failing row"));
    }

    // Contract

    @Test
    void theWrongMethodOrFormatIsAnsweredAsTheContractSays() throws Exception {
        var day = "?branch=" + MINE.branch() + "&date=" + this.day;
        assertWrongFormat(406, "GET", OPTIONS, "", "Accept", "application/xml");
        assertWrongFormat(406, "GET", APPOINTMENTS, day, "Accept", "application/xml");
        assertWrongFormat(406, "POST", APPOINTMENTS, "", "Accept", "application/xml");
        assertWrongFormat(415, "POST", APPOINTMENTS, "", "Content-Type", "text/plain");
        assertWrongFormat(405, "PUT", APPOINTMENTS, "", "Content-Type", "application/json");
        assertThat(dayList()).isEmpty();
    }

    private void assertWrongFormat(int status, String method, String path, String query, String header, String value)
            throws Exception {
        var request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + path.replace("{slug}", MINE.slug()) + query))
                .method(method, BodyPublishers.ofString(booking("09:00", 60).json()))
                .header("Idempotency-Key", UUID.randomUUID().toString());
        if (!header.equals("Content-Type")) {
            request.header("Content-Type", "application/json");
        }
        var response = HTTP.send(request.header(header, value).build(), BodyHandlers.ofString());
        var what = method + " " + path + " with " + value;
        assertThat(response.statusCode()).as(what).isEqualTo(status);
        assertThat(JSON.readTree(response.body()).at("/code").asString()).as(what).isEqualTo("validation_failed");
        // A method the contract doesn't have can't be looked up in it.
        if (status != 405) {
            var type = response.headers().firstValue("Content-Type").orElse("none");
            ApiContract.checkAnswer(method, path, status, type, response.body());
        }
    }

    @Test
    void theCodeAndTheContractDescribeTheSameOperations() {
        var inCode = new TreeSet<String>();
        requestMappingHandlerMapping.getHandlerMethods().forEach((mapping, method) -> {
            for (var path : mapping.getPatternValues()) {
                var parameters = new TreeSet<String>();
                for (var parameter : method.getMethodParameters()) {
                    var header = parameter.getParameterAnnotation(org.springframework.web.bind.annotation.RequestHeader.class);
                    if (header != null) {
                        parameters.add(header.value());
                    } else if (!parameter.hasParameterAnnotation(org.springframework.web.bind.annotation.RequestBody.class)) {
                        parameters.add(parameter.getParameter().getName());
                    }
                }
                mapping.getMethodsCondition().getMethods().stream()
                        .filter(_ -> path.startsWith("/api/"))
                        .forEach(verb -> inCode.add(verb + " " + path + " " + parameters));
            }
        });
        assertThat(inCode).isEqualTo(ApiContract.operations());
    }

    // Helpers

    private static String stackTrace(Throwable failure) {
        var text = new java.io.StringWriter();
        failure.printStackTrace(new java.io.PrintWriter(text));
        return text.toString();
    }

    private List<Answer> atOnce(IntFunction<Booking> bookings) throws Exception {
        var ready = new CountDownLatch(20);
        try (var threads = Executors.newFixedThreadPool(20)) {
            var tasks = IntStream.range(0, 20)
                    .mapToObj(number -> (Callable<Answer>) () -> {
                        var booking = bookings.apply(number);
                        ready.countDown();
                        ready.await();
                        return book(booking);
                    })
                    .map(threads::submit)
                    .toList();
            var answers = new ArrayList<Answer>();
            for (var task : tasks) {
                answers.add(task.get());
            }
            return answers;
        }
    }

    private Booking booking(String time, int minutes) {
        return new Booking(
                UUID.randomUUID(),
                Map.of(
                        "branchId", MINE.branch(),
                        "practitionerId", MINE.ana(),
                        "clientId", MINE.clients().getFirst(),
                        "serviceId", MINE.therapy(),
                        "date", day,
                        "startTime", time,
                        "lengthMinutes", minutes));
    }

    private record Booking(UUID key, Map<String, Object> details) {
        Booking with(String field, Object value) {
            var changed = fields();
            changed.put(field, value);
            return new Booking(key, changed);
        }

        Booking newKey() {
            return new Booking(UUID.randomUUID(), details);
        }

        Map<String, Object> fields() {
            return new java.util.HashMap<>(details);
        }

        String json() {
            return JSON.writeValueAsString(details);
        }
    }

    private record Answer(int status, JsonNode body) {}

    private Answer book(Booking booking) {
        ApiContract.checkRequest("POST", APPOINTMENTS, booking.json());
        return send("POST", APPOINTMENTS, MINE.slug(), "", booking.key().toString(), booking.json());
    }

    private Answer get(String path, String query) {
        return send("GET", path, MINE.slug(), query, null, null);
    }

    private List<JsonNode> dayList() {
        var list = get(APPOINTMENTS, "?branch=" + MINE.branch() + "&date=" + day).body();
        assertThat(list.at("/date").asString()).isEqualTo(day);
        return list.at("/appointments").valueStream().toList();
    }

    private Answer send(String method, String path, String slug, String query, String key, String body) {
        var request = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + path.replace("{slug}", slug) + query))
                .method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body))
                .header("Content-Type", "application/json");
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        try {
            var response = HTTP.send(request.build(), BodyHandlers.ofString());
            var type = response.headers().firstValue("Content-Type").orElse("none");
            ApiContract.checkAnswer(method, path, response.statusCode(), type, response.body());
            assertThat(response.headers().firstValue("Cache-Control")).as("section 7.5").contains("no-store");
            return new Answer(response.statusCode(), JSON.readTree(response.body()));
        } catch (IOException | InterruptedException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void assertProblem(Answer answer, int status, String code) {
        assertThat(answer.status()).as(answer.body().toString()).isEqualTo(status);
        assertThat(answer.body().at("/code").asString()).isEqualTo(code);
        assertThat(answer.body().at("/detail").asString())
                .isNotBlank()
                .doesNotContainPattern(Pattern.compile("Exception|SQL|org\\.|java", Pattern.CASE_INSENSITIVE));
    }

    private static List<String> errors(Answer answer) {
        return answer.body().at("/errors").valueStream()
                .map(error -> error.at("/field").asString() + " " + error.at("/reason").asString())
                .toList();
    }
}
