package io.github.fjgtalampas.dasurvia.scheduling;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** When a visit may start and how long it may last (section 5.2 of the plan). All times are the branch's own. */
final class BookingRules {

    private static final Duration SHORTEST = Duration.ofMinutes(5);
    private static final Duration LONGEST = Duration.ofHours(8);

    private BookingRules() {}

    static List<BrokenRule> check(LocalDateTime start, Duration length, ZoneId branch, Instant now) {
        var broken = new ArrayList<BrokenRule>();
        var day = start.toLocalDate();
        var today = LocalDate.ofInstant(now, branch);

        if (day.isBefore(today)) {
            broken.add(BrokenRule.DAY_TOO_EARLY);
        }
        if (day.isAfter(lastBookableDate(today))) {
            broken.add(BrokenRule.DAY_TOO_LATE);
        }
        if (start.getMinute() % 30 != 0 || start.getSecond() != 0 || start.getNano() != 0) {
            broken.add(BrokenRule.START_NOT_ON_HALF_HOUR);
        }
        if (branch.getRules().getValidOffsets(start).isEmpty()) {
            broken.add(BrokenRule.TIME_DOES_NOT_EXIST);
        }
        if (!isAllowed(length)) {
            broken.add(BrokenRule.LENGTH_NOT_ALLOWED);
        } else if (day.isBefore(LocalDate.MAX) && endsAfterMidnight(start, length, branch)) {
            broken.add(BrokenRule.PAST_MIDNIGHT);
        }
        return broken;
    }

    /** The same date 12 months ahead, or the last day of that month if the date doesn't exist (BR-05). */
    static LocalDate lastBookableDate(LocalDate today) {
        return today.plusMonths(12);
    }

    private static boolean isAllowed(Duration length) {
        return length.compareTo(SHORTEST) >= 0
                && length.compareTo(LONGEST) <= 0
                && length.toSeconds() % SHORTEST.toSeconds() == 0;
    }

    /** Compares exact instants, because a day is 23 or 25 hours long when daylight saving starts or ends. */
    private static boolean endsAfterMidnight(LocalDateTime start, Duration length, ZoneId branch) {
        var end = start.atZone(branch).toInstant().plus(length);
        return end.isAfter(start.toLocalDate().plusDays(1).atStartOfDay(branch).toInstant());
    }
}
