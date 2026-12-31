package io.github.fjgtalampas.dasurvia.scheduling;

import java.util.List;

/** How a booking request ended. */
public sealed interface BookingResult {

    /** The appointment exists. {@code created} is false when this request had already been carried out before. */
    record Booked(Appointment appointment, boolean created) implements BookingResult {}

    /** Nothing was saved. */
    record Refused(Reason reason) implements BookingResult {}

    /** Nothing was saved, because the request breaks one or more rules. */
    record Invalid(List<BrokenRule> rules) implements BookingResult {}

    enum Reason {
        SLOT_TAKEN,
        CLIENT_BUSY,
        KEY_REUSED,
        UNKNOWN_BRANCH,
        UNKNOWN_PRACTITIONER,
        UNKNOWN_CLIENT,
        UNKNOWN_SERVICE
    }
}
