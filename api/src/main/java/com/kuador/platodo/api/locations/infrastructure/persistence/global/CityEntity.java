package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import java.util.UUID;

import com.kuador.platodo.api.locations.domain.City;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Row of {@code global.location_city} (migration V12). */
@Entity
@Table(name = "location_city")
class CityEntity {

    @Id
    private UUID id;
    @Column(nullable = false)
    private String name;
    @Column(name = "search_name", nullable = false)
    private String searchName;
    @Column(name = "country_code", nullable = false, updatable = false)
    private String countryCode;
    @Column(name = "dpa_code", updatable = false)
    private String dpaCode;
    @Column(nullable = false)
    private boolean active;

    protected CityEntity() {
    }

    CityEntity(City city) {
        this.id = city.id();
        this.countryCode = city.countryCode();
        this.dpaCode = city.dpaCode();
        apply(city);
    }

    void apply(City city) {
        this.name = city.name();
        this.searchName = city.searchName();
        this.active = city.active();
    }

    City toCity() {
        return new City(id, name, countryCode, dpaCode, active);
    }
}
