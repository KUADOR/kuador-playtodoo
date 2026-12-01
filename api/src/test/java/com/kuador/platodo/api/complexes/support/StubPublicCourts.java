package com.kuador.platodo.api.complexes.support;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.kuador.platodo.api.complexes.application.port.out.PublicCourts;
import com.kuador.platodo.api.complexes.domain.OpeningHours;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** Courts given by the test, per tenant; each one operates every day with the same hours. */
public final class StubPublicCourts implements PublicCourts {

    private final TenantKeyed<Map<UUID, Court>> courts = new TenantKeyed<>(tenant -> new ConcurrentHashMap<>());

    /** Adds a court to the courts answered without a tenant scope. */
    public UUID addCourt(String name, Long pricePerHourCents, Duration slotDuration, OpeningHours... hours) {
        return addCourt(TenantKeyed.UNSCOPED, name, pricePerHourCents, slotDuration, hours);
    }

    /** Adds a court with a given id to the courts answered without a tenant scope, for example a booked court. */
    public void addCourt(UUID id, String name, Long pricePerHourCents, Duration slotDuration, OpeningHours... hours) {
        addCourt(TenantKeyed.UNSCOPED, id, name, pricePerHourCents, slotDuration, hours);
    }

    public UUID addCourt(TenantId tenant, String name, Long pricePerHourCents, Duration slotDuration,
            OpeningHours... hours) {
        UUID id = UUID.randomUUID();
        addCourt(tenant, id, name, pricePerHourCents, slotDuration, hours);
        return id;
    }

    /** Adds a court with a given id, for example the same id in two tenants. */
    public void addCourt(TenantId tenant, UUID id, String name, Long pricePerHourCents, Duration slotDuration,
            OpeningHours... hours) {
        courts.of(tenant).put(id, new Court(new PublicCourt(id, name, pricePerHourCents),
                new CourtDay(slotDuration, List.of(hours))));
    }

    /** Forgets everything given so far, for a test context shared by several tests. */
    public void clear() {
        courts.clear();
    }

    @Override
    public List<PublicCourt> activeCourts() {
        return courts.ofCurrentScope().values().stream().map(Court::court).toList();
    }

    @Override
    public Optional<CourtDay> dayOf(UUID courtId, LocalDate date) {
        return Optional.ofNullable(courts.ofCurrentScope().get(courtId)).map(Court::day);
    }

    private record Court(PublicCourt court, CourtDay day) {
    }
}
