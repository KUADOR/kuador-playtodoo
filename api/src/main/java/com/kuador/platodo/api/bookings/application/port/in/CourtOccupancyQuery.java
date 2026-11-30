package com.kuador.platodo.api.bookings.application.port.in;

import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.bookings.domain.TimePeriod;

/**
 * Lets other modules read the occupancy of a court of the active tenant without a player session, for example the
 * public availability of Complexes and courts (ADR-008 D7 and D18). Bookings stays the single source of truth of the
 * occupancy (D4): holders and kinds are never disclosed.
 */
public interface CourtOccupancyQuery {

    /**
     * Periods of the court taken by a confirmed booking or block, or by a pending booking not overdue now, that
     * overlap {@code range}; ordered by start.
     */
    List<TimePeriod> occupiedPeriods(UUID courtId, TimePeriod range);
}
