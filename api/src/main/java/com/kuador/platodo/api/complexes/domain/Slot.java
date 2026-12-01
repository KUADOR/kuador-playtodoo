package com.kuador.platodo.api.complexes.domain;

import java.util.Objects;

/** One slot of a court offered to players, with its status. Who holds an occupied slot is never part of it. */
public record Slot(TimeRange range, SlotStatus status) {

    public Slot {
        Objects.requireNonNull(range, "range");
        Objects.requireNonNull(status, "status");
    }
}
