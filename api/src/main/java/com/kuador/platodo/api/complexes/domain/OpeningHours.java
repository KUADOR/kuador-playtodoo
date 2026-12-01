package com.kuador.platodo.api.complexes.domain;

import java.time.LocalTime;
import java.util.Objects;

/**
 * A stretch of a day in which a court operates, in local time of the complex. {@link LocalTime#MIDNIGHT} as
 * {@code closes} means the end of the day, so a court open from 18:00 until midnight is {@code 18:00-00:00}.
 */
public record OpeningHours(LocalTime opens, LocalTime closes) {

    public OpeningHours {
        Objects.requireNonNull(opens, "opens");
        Objects.requireNonNull(closes, "closes");
        if (!closesAtEndOfDay(closes) && !opens.isBefore(closes)) {
            throw new IllegalArgumentException("Opening hours must open before they close: " + opens + " - " + closes);
        }
    }

    /** Whether the stretch runs until the end of the day. */
    public boolean closesAtEndOfDay() {
        return closesAtEndOfDay(closes);
    }

    private static boolean closesAtEndOfDay(LocalTime closes) {
        return closes.equals(LocalTime.MIDNIGHT);
    }
}
