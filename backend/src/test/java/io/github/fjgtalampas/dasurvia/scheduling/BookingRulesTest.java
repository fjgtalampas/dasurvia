package io.github.fjgtalampas.dasurvia.scheduling;

import static io.github.fjgtalampas.dasurvia.scheduling.BrokenRule.DAY_TOO_EARLY;
import static io.github.fjgtalampas.dasurvia.scheduling.BrokenRule.DAY_TOO_LATE;
import static io.github.fjgtalampas.dasurvia.scheduling.BrokenRule.LENGTH_NOT_ALLOWED;
import static io.github.fjgtalampas.dasurvia.scheduling.BrokenRule.PAST_MIDNIGHT;
import static io.github.fjgtalampas.dasurvia.scheduling.BrokenRule.START_NOT_ON_HALF_HOUR;
import static io.github.fjgtalampas.dasurvia.scheduling.BrokenRule.TIME_DOES_NOT_EXIST;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** TC-14. The expected results come from the plan's rules, worked out by hand. */
class BookingRulesTest {

    private static final ZoneId MANILA = ZoneId.of("Asia/Manila");
    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    /** Noon in Manila. */
    private static final Instant NOW = Instant.parse("2026-12-31T04:00:00Z");

    /** BR-16, and Accept when 10. */
    @ParameterizedTest
    @CsvSource({
        "09:00, true", "09:30, true", "00:00, true", "23:30, true",
        "09:07, false", "09:15, false", "09:29, false", "09:31, false", "09:00:01, false", "09:30:00.5, false"
    })
    void visitsStartOnTheHourOrHalfHour(String time, boolean allowed) {
        assertThat(check("2027-01-04T" + time, 5)).isEqualTo(allowed ? List.of() : List.of(START_NOT_ON_HALF_HOUR));
    }

    /** BR-03. */
    @ParameterizedTest
    @CsvSource({
        "5, true", "45, true", "60, true", "480, true",
        "0, false", "-30, false", "4, false", "7, false", "62, false", "485, false", "2147483647, false"
    })
    void lengthsAreFiveMinutesToEightHoursInStepsOfFive(int minutes, boolean allowed) {
        assertThat(check("2027-01-04T09:00", minutes)).isEqualTo(allowed ? List.of() : List.of(LENGTH_NOT_ALLOWED));
    }

    /** BR-15, and Accept when 10. */
    @ParameterizedTest
    @CsvSource({
        "23:00, 60, true", "23:30, 30, true", "16:00, 480, true",
        "23:00, 65, false", "23:30, 35, false", "16:30, 480, false"
    })
    void visitsEndByMidnight(String time, int minutes, boolean allowed) {
        assertThat(check("2027-01-04T" + time, minutes)).isEqualTo(allowed ? List.of() : List.of(PAST_MIDNIGHT));
    }

    /** BR-05. "Today" is the branch's day, and all of it counts, for walk-ins. */
    @ParameterizedTest
    @CsvSource({
        // now in UTC, day in Manila, result
        "2026-12-31T04:00:00Z, 2026-12-31T00:00, ",
        "2026-12-31T04:00:00Z, 2026-12-30T23:30, DAY_TOO_EARLY",
        "2026-12-31T15:59:59Z, 2026-12-31T09:00, ",
        "2026-12-31T16:00:00Z, 2026-12-31T09:00, DAY_TOO_EARLY",
        "2026-12-31T16:00:00Z, 2027-01-01T00:00, ",
        // exactly 12 months ahead
        "2026-12-31T04:00:00Z, 2027-12-31T23:30, ",
        "2026-12-31T04:00:00Z, 2028-01-01T00:00, DAY_TOO_LATE",
        // 29 February has no twin the year after, so the last day of that month counts
        "2028-02-29T04:00:00Z, 2029-02-28T09:00, ",
        "2028-02-29T04:00:00Z, 2029-03-01T09:00, DAY_TOO_LATE",
        "2027-02-28T04:00:00Z, 2028-02-28T09:00, ",
        "2027-02-28T04:00:00Z, 2028-02-29T09:00, DAY_TOO_LATE"
    })
    void visitsAreBookedFromTodayToTheSameDateTwelveMonthsAhead(Instant now, LocalDateTime start, BrokenRule broken) {
        assertThat(BookingRules.check(start, Duration.ofMinutes(5), MANILA, now))
                .isEqualTo(broken == null ? List.of() : List.of(broken));
    }

    @Test
    void theLastBookableDateIsTheOneTheRuleUses() {
        assertThat(BookingRules.lastBookableDate(LocalDate.of(2028, 2, 29))).isEqualTo(LocalDate.of(2029, 2, 28));
        assertThat(BookingRules.lastBookableDate(LocalDate.of(2026, 12, 31))).isEqualTo(LocalDate.of(2027, 12, 31));
    }

    /** New York skips 2:00 to 3:00 AM on 14 March 2027, and has 1:00 to 2:00 AM twice on 7 November 2027. */
    @Test
    void daylightSavingChangesTheDayNotTheRules() {
        assertThat(checkIn(NEW_YORK, "2027-03-14T02:30", 30)).containsExactly(TIME_DOES_NOT_EXIST);
        assertThat(checkIn(NEW_YORK, "2027-03-14T03:00", 30)).isEmpty();
        assertThat(checkIn(NEW_YORK, "2027-11-07T01:30", 30)).isEmpty();
        // The clock moves inside the visit, so 8 hours from midnight end at 9:00 or 7:00, still the same day.
        assertThat(checkIn(NEW_YORK, "2027-03-14T00:00", 480)).isEmpty();
        assertThat(checkIn(NEW_YORK, "2027-11-07T00:00", 480)).isEmpty();
        assertThat(checkIn(NEW_YORK, "2027-11-07T23:30", 35)).containsExactly(PAST_MIDNIGHT);
    }

    @Test
    void everyBrokenRuleIsReportedAtOnce() {
        assertThat(check("2026-12-30T09:07", 62)).containsExactlyInAnyOrder(START_NOT_ON_HALF_HOUR, LENGTH_NOT_ALLOWED, DAY_TOO_EARLY);
        assertThat(check("2028-06-01T23:30", 60)).containsExactlyInAnyOrder(PAST_MIDNIGHT, DAY_TOO_LATE);
    }

    @Test
    void absurdDatesAreRefusedLikeAnyOther() {
        assertThat(BookingRules.check(LocalDateTime.MAX, Duration.ofMinutes(5), MANILA, NOW)).contains(DAY_TOO_LATE);
        assertThat(BookingRules.check(LocalDateTime.MIN, Duration.ofMinutes(5), MANILA, NOW)).contains(DAY_TOO_EARLY);
    }

    private static List<BrokenRule> check(String start, int minutes) {
        return checkIn(MANILA, start, minutes);
    }

    private static List<BrokenRule> checkIn(ZoneId zone, String start, int minutes) {
        return BookingRules.check(LocalDateTime.parse(start), Duration.ofMinutes(minutes), zone, NOW);
    }
}
