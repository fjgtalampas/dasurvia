package io.github.fjgtalampas.dasurvia.scheduling;

/** A booking rule from section 5.2 of the plan that a request doesn't follow. */
public enum BrokenRule {
    /** BR-16. */
    START_NOT_ON_HALF_HOUR,
    /** The clock at the branch skips this time, because daylight saving starts. */
    TIME_DOES_NOT_EXIST,
    /** BR-03. */
    LENGTH_NOT_ALLOWED,
    /** BR-15. */
    PAST_MIDNIGHT,
    /** BR-05. */
    DAY_TOO_EARLY,
    /** BR-05. */
    DAY_TOO_LATE
}
