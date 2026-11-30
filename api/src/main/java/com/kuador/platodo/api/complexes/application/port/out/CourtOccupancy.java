package com.kuador.platodo.api.complexes.application.port.out;

import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.TimeRange;

/**
 * Occupied periods of a court of the active tenant, read live from Bookings, the single source of truth of the
 * occupancy (decision D4 of the architecture and D7 of ADR-008). Holders and kinds are never disclosed.
 */
public interface CourtOccupancy {

    /** Periods taken by a booking that is neither cancelled nor expired, or by a block, that overlap {@code range}. */
    List<TimeRange> occupiedDuring(UUID courtId, TimeRange range);
}
