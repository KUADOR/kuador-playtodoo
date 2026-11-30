package com.kuador.platodo.api.bookings.application;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.bookings.application.port.in.CourtOccupancyQuery;
import com.kuador.platodo.api.bookings.application.port.out.BookingRepository;
import com.kuador.platodo.api.bookings.domain.TimePeriod;

/**
 * Occupancy of a court for other modules, read from the bookings table as the single source of truth (D4). A pending
 * booking past its deadline no longer occupies its slot, even before the expiry job marks it.
 */
public class ReadCourtOccupancy implements CourtOccupancyQuery {

    private final BookingRepository bookings;
    private final Clock clock;

    public ReadCourtOccupancy(BookingRepository bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Override
    public List<TimePeriod> occupiedPeriods(UUID courtId, TimePeriod range) {
        return bookings.findOccupiedPeriods(courtId, range, clock.instant());
    }
}
