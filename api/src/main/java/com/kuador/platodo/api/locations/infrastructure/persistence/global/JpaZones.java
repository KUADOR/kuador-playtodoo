package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.locations.application.port.out.Zones;
import com.kuador.platodo.api.locations.domain.Zone;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;

/** Zones through the global persistence unit. */
public final class JpaZones implements Zones {

    private static final String OF_CITY =
            "SELECT z FROM ZoneEntity z WHERE z.cityId = :cityId ORDER BY z.searchName, z.id";
    private static final String OF_CITY_BY_STATE = """
            SELECT z FROM ZoneEntity z WHERE z.cityId = :cityId AND z.active = :active ORDER BY z.searchName, z.id
            """;

    private final EntityManager global;

    /** {@code global} must be an entity manager of the global persistence unit. */
    public JpaZones(EntityManager global) {
        this.global = global;
    }

    @Override
    public List<Zone> ofCity(UUID cityId, Optional<Boolean> active) {
        TypedQuery<ZoneEntity> query = active
                .map(state -> global.createQuery(OF_CITY_BY_STATE, ZoneEntity.class).setParameter("active", state))
                .orElseGet(() -> global.createQuery(OF_CITY, ZoneEntity.class));
        return query.setParameter("cityId", cityId).getResultList().stream()
                .map(ZoneEntity::toZone)
                .toList();
    }

    @Override
    public Optional<Zone> find(UUID id) {
        return Optional.ofNullable(global.find(ZoneEntity.class, id)).map(ZoneEntity::toZone);
    }

    @Override
    public Optional<Zone> lock(UUID id) {
        return Optional.ofNullable(global.find(ZoneEntity.class, id, LockModeType.PESSIMISTIC_WRITE))
                .map(ZoneEntity::toZone);
    }

    @Override
    public void insert(Zone zone) {
        global.persist(new ZoneEntity(zone));
        UniqueLocationIndexes.flush(global);
    }

    @Override
    public void update(Zone zone) {
        ZoneEntity row = global.find(ZoneEntity.class, zone.id());
        if (row == null) {
            throw new IllegalStateException("Zone " + zone.id() + " does not exist");
        }
        row.apply(zone);
        UniqueLocationIndexes.flush(global);
    }
}
