package com.kuador.platodo.api.complexes.infrastructure.failclosed;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;

/**
 * Used until the module that registers courts provides their price and schedule: the complex shows no court and every
 * court is reported as not found, so no slot is offered with an invented schedule.
 */
public class UnconfiguredPublicCourts implements PublicCourts {

    @Override
    public List<PublicCourt> activeCourts() {
        return List.of();
    }

    @Override
    public Optional<CourtDay> dayOf(UUID courtId, LocalDate date) {
        return Optional.empty();
    }
}
