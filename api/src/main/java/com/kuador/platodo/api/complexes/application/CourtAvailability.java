package com.kuador.platodo.api.complexes.application;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.Slot;

/** The slots of a court on a local date that have not started yet, ordered by start. */
public record CourtAvailability(UUID courtId, LocalDate date, ZoneId timeZone, Duration slotDuration,
        List<Slot> slots) {

    public CourtAvailability {
        slots = List.copyOf(slots);
    }
}
