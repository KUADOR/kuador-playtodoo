package com.kuador.platodo.api.complexes.infrastructure.web;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.CourtAvailability;
import com.kuador.platodo.api.complexes.domain.Slot;
import com.kuador.platodo.api.complexes.domain.SlotStatus;

/** {@code CourtAvailability} schema of {@code contracts/public-complexes.openapi.yaml}. */
record CourtAvailabilityResponse(UUID courtId, LocalDate date, String timeZone, long slotMinutes,
        List<SlotResponse> slots) {

    static CourtAvailabilityResponse of(CourtAvailability availability) {
        ZoneId timeZone = availability.timeZone();
        return new CourtAvailabilityResponse(
                availability.courtId(),
                availability.date(),
                timeZone.getId(),
                availability.slotDuration().toMinutes(),
                availability.slots().stream().map(slot -> SlotResponse.of(slot, timeZone)).toList());
    }

    /** Instants with the offset of the time zone of the complex, as the contract shows them. */
    record SlotResponse(OffsetDateTime start, OffsetDateTime end, SlotStatus status) {

        static SlotResponse of(Slot slot, ZoneId timeZone) {
            return new SlotResponse(
                    slot.range().start().atZone(timeZone).toOffsetDateTime(),
                    slot.range().end().atZone(timeZone).toOffsetDateTime(),
                    slot.status());
        }
    }
}
