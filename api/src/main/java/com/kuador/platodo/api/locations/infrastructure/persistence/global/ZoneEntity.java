package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import java.util.UUID;

import com.kuador.platodo.api.locations.domain.Zone;
import com.kuador.platodo.api.locations.domain.ZoneType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Row of {@code global.location_zone} (migration V12). */
@Entity
@Table(name = "location_zone")
class ZoneEntity {

    @Id
    private UUID id;
    @Column(name = "city_id", nullable = false, updatable = false)
    private UUID cityId;
    @Column(nullable = false)
    private String name;
    @Column(name = "search_name", nullable = false)
    private String searchName;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ZoneType type;
    @Column(name = "dpa_code", updatable = false)
    private String dpaCode;
    @Column(nullable = false)
    private boolean active;

    protected ZoneEntity() {
    }

    ZoneEntity(Zone zone) {
        this.id = zone.id();
        this.cityId = zone.cityId();
        this.type = zone.type();
        this.dpaCode = zone.dpaCode();
        apply(zone);
    }

    void apply(Zone zone) {
        this.name = zone.name();
        this.searchName = zone.searchName();
        this.active = zone.active();
    }

    Zone toZone() {
        return new Zone(id, cityId, name, type, dpaCode, active);
    }
}
