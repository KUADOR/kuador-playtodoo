package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.locations.application.port.out.Cities;
import com.kuador.platodo.api.locations.domain.City;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;

/** Cities through the global persistence unit. */
public final class JpaCities implements Cities {

    private static final String ALL = "SELECT c FROM CityEntity c ORDER BY c.searchName, c.id";
    private static final String BY_STATE =
            "SELECT c FROM CityEntity c WHERE c.active = :active ORDER BY c.searchName, c.id";

    private final EntityManager global;

    /** {@code global} must be an entity manager of the global persistence unit. */
    public JpaCities(EntityManager global) {
        this.global = global;
    }

    @Override
    public List<City> list(Optional<Boolean> active) {
        TypedQuery<CityEntity> query = active
                .map(state -> global.createQuery(BY_STATE, CityEntity.class).setParameter("active", state))
                .orElseGet(() -> global.createQuery(ALL, CityEntity.class));
        return query.getResultList().stream()
                .map(CityEntity::toCity)
                .toList();
    }

    @Override
    public Optional<City> find(UUID id) {
        return Optional.ofNullable(global.find(CityEntity.class, id)).map(CityEntity::toCity);
    }

    @Override
    public Optional<City> lock(UUID id) {
        return Optional.ofNullable(global.find(CityEntity.class, id, LockModeType.PESSIMISTIC_WRITE))
                .map(CityEntity::toCity);
    }

    @Override
    public void insert(City city) {
        global.persist(new CityEntity(city));
        UniqueLocationIndexes.flush(global);
    }

    @Override
    public void update(City city) {
        CityEntity row = global.find(CityEntity.class, city.id());
        if (row == null) {
            throw new IllegalStateException("City " + city.id() + " does not exist");
        }
        row.apply(city);
        UniqueLocationIndexes.flush(global);
    }
}
