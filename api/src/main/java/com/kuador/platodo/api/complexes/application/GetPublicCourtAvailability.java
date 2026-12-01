package com.kuador.platodo.api.complexes.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.CourtOccupancy;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts.CourtDay;
import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;
import com.kuador.platodo.api.complexes.domain.ComplexDefaults;
import com.kuador.platodo.api.complexes.domain.DailySlots;
import com.kuador.platodo.api.complexes.domain.TimeRange;

/**
 * Free and occupied slots of a court of the complex resolved from the subdomain, read live from its bookings and
 * blocks (no cache, D7 of ADR-008). Slots that already started are not offered. No session is required.
 */
public class GetPublicCourtAvailability {

    private final ResolvedComplex complex;
    private final PublicCourts courts;
    private final CourtOccupancy occupancy;
    private final Clock clock;

    public GetPublicCourtAvailability(ResolvedComplex complex, PublicCourts courts, CourtOccupancy occupancy,
            Clock clock) {
        this.complex = complex;
        this.courts = courts;
        this.occupancy = occupancy;
        this.clock = clock;
    }

    /**
     * @param date local date in the time zone of the complex
     * @throws ComplexUnavailableException if the complex is not active
     * @throws CourtNotFoundException      if the complex has no active court with this id
     */
    public CourtAvailability on(UUID courtId, LocalDate date) {
        ActiveComplex.require(complex);
        CourtDay day = courts.dayOf(courtId, date).orElseThrow(() -> new CourtNotFoundException(courtId));
        ZoneId timeZone = ComplexDefaults.TIME_ZONE;
        DailySlots slots = new DailySlots(date, timeZone, day.slotDuration(), day.openingHours());
        Instant now = clock.instant();
        List<TimeRange> occupied = slots.span()
                .filter(span -> span.end().isAfter(now))
                .map(span -> occupancy.occupiedDuring(courtId, span))
                .orElse(List.of());
        return new CourtAvailability(courtId, date, timeZone, day.slotDuration(), slots.offeredAfter(now, occupied));
    }
}
