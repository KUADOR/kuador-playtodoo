package com.kuador.platodo.api.complexes.support;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import com.kuador.platodo.api.complexes.application.port.out.CourtOccupancy;
import com.kuador.platodo.api.complexes.domain.TimeRange;

/** Occupied periods given by the test; it records the ranges it was asked about. */
public final class StubCourtOccupancy implements CourtOccupancy {

    private final Map<UUID, List<TimeRange>> occupied = new ConcurrentHashMap<>();
    private final List<TimeRange> asked = new CopyOnWriteArrayList<>();

    public void occupy(UUID courtId, TimeRange period) {
        occupied.computeIfAbsent(courtId, court -> new CopyOnWriteArrayList<>()).add(period);
    }

    public List<TimeRange> askedRanges() {
        return List.copyOf(asked);
    }

    @Override
    public List<TimeRange> occupiedDuring(UUID courtId, TimeRange range) {
        asked.add(range);
        return occupied.getOrDefault(courtId, List.of()).stream().filter(range::overlaps).toList();
    }
}
