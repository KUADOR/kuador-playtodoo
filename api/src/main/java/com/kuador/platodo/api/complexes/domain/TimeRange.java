package com.kuador.platodo.api.complexes.domain;

import java.time.Instant;
import java.util.Objects;

/** Half-open time range {@code [start, end)}: 18:00-19:00 and 19:00-20:00 are adjacent, not overlapping. */
public record TimeRange(Instant start, Instant end) {

    public TimeRange {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("Range start must be before its end: " + start + " - " + end);
        }
    }

    public boolean overlaps(TimeRange other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
