package io.github.fjgtalampas.dasurvia.scheduling;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fjgtalampas.dasurvia.TestClinic;
import io.github.fjgtalampas.dasurvia.TestClock;
import io.github.fjgtalampas.dasurvia.TestDatabase;
import io.github.fjgtalampas.dasurvia.audit.Actor;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Booked;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Reason;
import io.github.fjgtalampas.dasurvia.scheduling.BookingResult.Refused;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Each test normally takes about a second. Without any row locks the answers stay right, but requests wait behind
 * deadlocks for minutes, so the time limit is part of the test.
 */
@Timeout(30)
@Import(TestClock.Config.class)
@SpringBootTest(webEnvironment = WebEnvironment.NONE)
class BookingServiceTest {

    private static final int AT_ONCE = 20;
    private static final int ROUNDS = 25;
    private static final LocalDateTime NINE = LocalDateTime.of(2027, 1, 4, 9, 0);
    private static final Instant NINE_IN_MANILA = Instant.parse("2027-01-04T01:00:00Z");
    private static final Duration HOUR = Duration.ofHours(1);
    private static final Duration HALF_HOUR = Duration.ofMinutes(30);

    @Autowired
    private BookingService bookings;

    private final Actor staff = Actor.member(UUID.randomUUID());
    private TestClinic clinic;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry properties) {
        TestDatabase.useIn(properties);
    }

    @BeforeEach
    void newClinic() {
        clinic = TestClinic.create();
    }

    @Test
    void aBookingIsSavedWithOneHistoryRecord() {
        var request = request(clinic.ana(), client(0), NINE, Duration.ofMinutes(90));

        var booked = (Booked) book(request);

        assertThat(booked.created()).isTrue();
        assertThat(booked.appointment().startsAt()).isEqualTo(NINE_IN_MANILA);
        assertThat(booked.appointment().endsAt()).isEqualTo(NINE_IN_MANILA.plus(Duration.ofMinutes(90)));
        assertThat(booked.appointment().serviceName()).isEqualTo("Therapy");
        assertThat(booked.appointment().status()).isEqualTo("BOOKED");
        assertThat(clinic.appointments()).isEqualTo(1);
        // TC-06: who, what, which appointment, the new times, and the request key.
        assertThat(TestDatabase.asMigrator()
                        .sql("SELECT * FROM audit_event WHERE organization_id = ?")
                        .param(clinic.id())
                        .query()
                        .singleRow())
                .containsEntry("actor_type", "MEMBER")
                .containsEntry("actor_id", staff.id())
                .containsEntry("action", "APPOINTMENT_BOOKED")
                .containsEntry("appointment_id", booked.appointment().id())
                .containsEntry("new_status", "BOOKED")
                .containsEntry("new_starts_at", java.sql.Timestamp.from(NINE_IN_MANILA))
                .containsEntry("new_ends_at", java.sql.Timestamp.from(NINE_IN_MANILA.plus(Duration.ofMinutes(90))))
                .containsEntry("request_key", request.requestKey());
    }

    /** Accept when 2. */
    @Test
    void anOverlapForThePractitionerIsRefused() {
        book(request(clinic.ana(), client(0), NINE, HOUR));

        assertRefused(book(request(clinic.ana(), client(1), NINE.plus(HALF_HOUR), HOUR)), Reason.SLOT_TAKEN);
        assertThat(clinic.appointments()).isEqualTo(1);
        assertThat(clinic.historyRecords()).isEqualTo(1);
    }

    /** Accept when 3, BR-02. */
    @Test
    void backToBackVisitsAreAccepted() {
        book(request(clinic.ana(), client(0), NINE, HOUR));

        assertCreated(book(request(clinic.ana(), client(1), NINE.plus(HOUR), HOUR)));
        assertCreated(book(request(clinic.ana(), client(2), NINE.minus(HOUR), HOUR)));
    }

    /** Accept when 4. */
    @Test
    void aClientCannotBeInTwoPlaces() {
        book(request(clinic.ana(), client(0), NINE, HOUR));

        assertRefused(book(request(clinic.ben(), client(0), NINE.plus(HALF_HOUR), HOUR)), Reason.CLIENT_BUSY);
    }

    /** BR-04. */
    @Test
    void cancelledVisitsAndNoShowsFreeTheTimeAndTheOthersHoldIt() {
        for (var status : List.of("CANCELLED", "NO_SHOW", "BOOKED", "CHECKED_IN", "COMPLETED")) {
            var day = TestClinic.create();
            var first = (Booked) bookings.book(day.id(), staff, request(day, day.ana(), day.clients().get(0), NINE, HOUR));
            TestDatabase.asMigrator()
                    .sql("UPDATE appointment SET status = ? WHERE id = ?")
                    .params(status, first.appointment().id())
                    .update();

            var second = bookings.book(day.id(), staff, request(day, day.ana(), day.clients().get(1), NINE, HOUR));

            assertThat(second instanceof Booked).as(status).isEqualTo(List.of("CANCELLED", "NO_SHOW").contains(status));
        }
    }

    @Test
    void whatIsNotInThisClinicIsUnknown() {
        var other = TestClinic.create();
        var good = request(clinic.ana(), client(0), NINE, HOUR);

        assertRefused(book(request(other.ana(), client(0), NINE, HOUR)), Reason.UNKNOWN_PRACTITIONER);
        assertRefused(book(request(clinic.ana(), other.clients().getFirst(), NINE, HOUR)), Reason.UNKNOWN_CLIENT);
        assertRefused(
                book(new BookingRequest(
                        good.requestKey(), other.branch(), good.practitionerId(), good.clientId(), good.serviceId(), NINE, HOUR)),
                Reason.UNKNOWN_BRANCH);
        assertRefused(
                book(new BookingRequest(
                        good.requestKey(), good.branchId(), good.practitionerId(), good.clientId(), other.therapy(), NINE, HOUR)),
                Reason.UNKNOWN_SERVICE);
        assertThat(clinic.appointments()).isZero();
        assertThat(clinic.historyRecords()).isZero();
    }

    @Test
    void someoneWhoIsNoLongerActiveCannotBeBooked() {
        TestDatabase.asMigrator().sql("UPDATE practitioner SET active = false WHERE id = ?").param(clinic.ana()).update();
        assertRefused(book(request(clinic.ana(), client(0), NINE, HOUR)), Reason.UNKNOWN_PRACTITIONER);

        TestDatabase.asMigrator().sql("UPDATE service SET active = false WHERE id = ?").param(clinic.therapy()).update();
        assertRefused(book(request(clinic.ben(), client(0), NINE, HOUR)), Reason.UNKNOWN_SERVICE);
    }

    /** TC-12: the answer was lost, so the page asks again. */
    @Test
    void aRetryReturnsTheSameAppointmentAsItIsNowAndAddsNoHistory() {
        var request = request(clinic.ana(), client(0), NINE, HOUR);
        var first = (Booked) book(request);
        TestDatabase.asMigrator()
                .sql("UPDATE appointment SET status = 'CANCELLED', version = 1 WHERE id = ?")
                .param(first.appointment().id())
                .update();
        assertCreated(book(request(clinic.ana(), client(1), NINE, HOUR)));

        var again = (Booked) book(request);

        assertThat(again.created()).isFalse();
        assertThat(again.appointment().id()).isEqualTo(first.appointment().id());
        assertThat(again.appointment().status()).isEqualTo("CANCELLED");
        assertThat(clinic.appointments()).isEqualTo(2);
        assertThat(clinic.historyRecords()).isEqualTo(2);
    }

    /** TC-12, and INV-06: the fingerprint covers every detail and the sender. */
    @Test
    void theSameKeyWithAnythingElseChangedIsRefused() {
        var original = request(clinic.ana(), client(0), NINE, HOUR);
        book(original);
        var key = original.requestKey();

        for (var changed : List.of(
                new BookingRequest(key, original.branchId(), clinic.ben(), client(0), clinic.therapy(), NINE, HOUR),
                new BookingRequest(key, original.branchId(), clinic.ana(), client(1), clinic.therapy(), NINE, HOUR),
                new BookingRequest(key, original.branchId(), clinic.ana(), client(0), clinic.therapy(), NINE.plus(HOUR), HOUR),
                new BookingRequest(key, original.branchId(), clinic.ana(), client(0), clinic.therapy(), NINE, HALF_HOUR),
                new BookingRequest(key, original.branchId(), clinic.ana(), client(0), UUID.randomUUID(), NINE, HOUR),
                new BookingRequest(key, UUID.randomUUID(), clinic.ana(), client(0), clinic.therapy(), NINE, HOUR))) {
            assertRefused(book(changed), Reason.KEY_REUSED);
        }
        assertRefused(bookings.book(clinic.id(), Actor.member(UUID.randomUUID()), original), Reason.KEY_REUSED);
        assertThat(clinic.appointments()).isEqualTo(1);
    }

    @Test
    void twoClinicsMayUseTheSameKey() {
        var other = TestClinic.create();
        var mine = request(clinic.ana(), client(0), NINE, HOUR);
        book(mine);

        assertCreated(bookings.book(
                other.id(),
                staff,
                new BookingRequest(
                        mine.requestKey(), other.branch(), other.ana(), other.clients().getFirst(), other.therapy(), NINE, HOUR)));
    }

    /** TC-02 and Accept when 5: different clients want the same slot at the same moment. */
    @Test
    void ofTwentyRequestsForOneSlotExactlyOneSucceeds() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            var start = NINE.plus(Duration.ofDays(round));

            var results = atOnce(number -> request(clinic.ana(), client(number), start, HOUR));

            assertThat(results).filteredOn(Booked.class::isInstance).hasSize(1);
            assertThat(results).filteredOn(new Refused(Reason.SLOT_TAKEN)::equals).hasSize(AT_ONCE - 1);
        }
        assertThat(clinic.appointments()).isEqualTo(ROUNDS);
        assertThat(clinic.historyRecords()).isEqualTo(ROUNDS);
    }

    /** TC-02, the other way round: one client, two practitioners. */
    @Test
    void aClientWantedByTwoPractitionersAtOnceGetsOneVisit() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            var start = NINE.plus(Duration.ofDays(round));

            var results = atOnce(number -> request(number % 2 == 0 ? clinic.ana() : clinic.ben(), client(0), start, HOUR));

            assertThat(results).filteredOn(Booked.class::isInstance).hasSize(1);
        }
        assertThat(clinic.appointments()).isEqualTo(ROUNDS);
    }

    /** TC-12 and Accept when 6. */
    @Test
    void twentyIdenticalRequestsMakeOneAppointmentAndAllSeeIt() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            var request = request(clinic.ana(), client(0), NINE.plus(Duration.ofDays(round)), HOUR);

            var results = atOnce(_ -> request);

            assertThat(results).allMatch(Booked.class::isInstance);
            assertThat(results).map(result -> ((Booked) result).appointment().id()).containsOnly(
                    ((Booked) results.getFirst()).appointment().id());
            assertThat(results).filteredOn(result -> ((Booked) result).created()).hasSize(1);
        }
        assertThat(clinic.appointments()).isEqualTo(ROUNDS);
        assertThat(clinic.historyRecords()).isEqualTo(ROUNDS);
    }

    /** The locks don't meet here, so the database's unique key decides (the third branch of section 7.3). */
    @Test
    void oneKeyUsedForTwoDifferentBookingsAtOnceSavesOneOfThem() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            var start = NINE.plus(Duration.ofDays(round));
            var one = request(clinic.ana(), client(0), start, HOUR);
            var two = new BookingRequest(
                    one.requestKey(), one.branchId(), clinic.ben(), client(1), one.serviceId(), start, HOUR);

            var results = atOnce(number -> number % 2 == 0 ? one : two);

            assertThat(results).filteredOn(Booked.class::isInstance).hasSize(AT_ONCE / 2);
            assertThat(results).filteredOn(new Refused(Reason.KEY_REUSED)::equals).hasSize(AT_ONCE / 2);
        }
        assertThat(clinic.appointments()).isEqualTo(ROUNDS);
    }

    /**
     * Section 7.4. The weaker lock used here lets a booking without its own client lock through, because the foreign key
     * alone doesn't wait for it.
     */
    @Test
    void aBookingLocksThePractitionerFirstAndThenWaitsForTheClient() throws Exception {
        // Closed in reverse, so a failure here lets go of the client before it waits for the booking.
        try (var threads = Executors.newSingleThreadExecutor();
                var pool = TestDatabase.migratorPool("dasurvia");
                var other = pool.getConnection();
                var sql = other.createStatement()) {
            other.setAutoCommit(false);
            sql.execute("SELECT 1 FROM client WHERE id = '" + client(0) + "' FOR NO KEY UPDATE");
            var booking = threads.submit(() -> book(request(clinic.ana(), client(0), NINE, HOUR)));
            waitUntilSomeoneWaitsForALock(booking);

            assertThat(booking.isDone()).as("booked without waiting for the client").isFalse();
            assertThat(TestDatabase.asMigrator()
                            .sql("SELECT id FROM practitioner WHERE id = ? FOR UPDATE SKIP LOCKED")
                            .param(clinic.ana())
                            .query(UUID.class)
                            .list())
                    .as("practitioners nobody has locked")
                    .isEmpty();
            other.commit();
            assertCreated(booking.get());
        }
    }

    /** Another program locks in the wrong order. PostgreSQL stops the booking, and the second try works. */
    @RepeatedTest(2)
    void aDeadlockIsTriedAgainInsteadOfShownAsAnError() throws Exception {
        try (var pool = TestDatabase.migratorPool("dasurvia");
                var rude = pool.getConnection();
                var threads = Executors.newSingleThreadExecutor()) {
            rude.setAutoCommit(false);
            // Waits longer than the booking before looking for a deadlock, so the booking is the one stopped.
            TestDatabase.asSuperuser("GRANT SET ON PARAMETER deadlock_timeout TO dasurvia_migrator");
            try (var sql = rude.createStatement()) {
                sql.execute("SET deadlock_timeout = '20s'");
                sql.execute("SELECT 1 FROM client WHERE id = '" + client(0) + "' FOR UPDATE");
                var booking = threads.submit(() -> book(request(clinic.ana(), client(0), NINE, HOUR)));
                waitUntilSomeoneWaitsForALock(booking);
                sql.execute("SELECT 1 FROM practitioner WHERE id = '" + clinic.ana() + "' FOR UPDATE");
                rude.commit();
                assertCreated(booking.get());
            }
        }
        assertThat(clinic.appointments()).isEqualTo(1);
        assertThat(clinic.historyRecords()).isEqualTo(1);
    }

    private static void waitUntilSomeoneWaitsForALock(Future<?> booking) throws InterruptedException {
        while (!booking.isDone()
                && TestDatabase.asMigrator()
                        .sql("SELECT count(*) FROM pg_locks WHERE NOT granted")
                        .query(Long.class)
                        .single()
                == 0) {
            Thread.sleep(5);
        }
    }

    private List<BookingResult> atOnce(IntFunction<BookingRequest> requests) throws Exception {
        var ready = new CountDownLatch(AT_ONCE);
        try (var threads = Executors.newFixedThreadPool(AT_ONCE)) {
            var tasks = IntStream.range(0, AT_ONCE)
                    .mapToObj(number -> (Callable<BookingResult>) () -> {
                        ready.countDown();
                        ready.await();
                        return book(requests.apply(number));
                    })
                    .map(threads::submit)
                    .toList();
            var results = new java.util.ArrayList<BookingResult>();
            for (var task : tasks) {
                results.add(task.get());
            }
            return results;
        }
    }

    private BookingResult book(BookingRequest request) {
        return bookings.book(clinic.id(), staff, request);
    }

    private UUID client(int number) {
        return clinic.clients().get(number);
    }

    private BookingRequest request(UUID practitioner, UUID client, LocalDateTime start, Duration length) {
        return request(clinic, practitioner, client, start, length);
    }

    private static BookingRequest request(TestClinic at, UUID practitioner, UUID client, LocalDateTime start, Duration length) {
        return new BookingRequest(UUID.randomUUID(), at.branch(), practitioner, client, at.therapy(), start, length);
    }

    private static void assertCreated(BookingResult result) {
        assertThat(result).isInstanceOfSatisfying(Booked.class, booked -> assertThat(booked.created()).isTrue());
    }

    private static void assertRefused(BookingResult result, Reason reason) {
        assertThat(result).isEqualTo(new Refused(reason));
    }
}
