package com.kuador.platodo.api.complexes.infrastructure.bookings;

import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.bookings.application.port.in.CourtOccupancyQuery;
import com.kuador.platodo.api.bookings.domain.TimePeriod;
import com.kuador.platodo.api.complexes.application.port.out.CourtOccupancy;
import com.kuador.platodo.api.complexes.domain.TimeRange;

/** Adapter of {@link CourtOccupancy} on the occupancy that Bookings offers to other modules. */
public class BookingsCourtOccupancy implements CourtOccupancy {

    private final CourtOccupancyQuery bookings;

    public BookingsCourtOccupancy(CourtOccupancyQuery bookings) {
        this.bookings = bookings;
    }

    @Override
    public List<TimeRange> occupiedDuring(UUID courtId, TimeRange range) {
        return bookings.occupiedPeriods(courtId, new TimePeriod(range.start(), range.end())).stream()
                .map(period -> new TimeRange(period.start(), period.end()))
                .toList();
    }
}
