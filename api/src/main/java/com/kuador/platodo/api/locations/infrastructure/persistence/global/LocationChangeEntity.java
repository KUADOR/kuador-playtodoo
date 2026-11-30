package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import java.time.Instant;
import java.util.UUID;

import com.kuador.platodo.api.locations.domain.LocationChange;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Row of {@code global.location_change} (migration V12). Insert only. */
@Entity
@Table(name = "location_change")
class LocationChangeEntity {

    private static final String CREATED = "CREATED";
    private static final String UPDATED = "UPDATED";

    @Id
    private UUID id;
    @Enumerated(EnumType.STRING)
    @Column(name = "location_kind", nullable = false, updatable = false)
    private LocationChange.Kind kind;
    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;
    @Column(nullable = false, updatable = false)
    private String action;
    @Column(name = "name_before", updatable = false)
    private String nameBefore;
    @Column(name = "active_before", updatable = false)
    private Boolean activeBefore;
    @Column(name = "name_after", nullable = false, updatable = false)
    private String nameAfter;
    @Column(name = "active_after", nullable = false, updatable = false)
    private boolean activeAfter;
    @Column(name = "changed_by", nullable = false, updatable = false)
    private UUID changedBy;
    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    protected LocationChangeEntity() {
    }

    LocationChangeEntity(LocationChange change) {
        this.id = change.id();
        this.kind = change.kind();
        this.locationId = change.locationId();
        this.action = change.isCreation() ? CREATED : UPDATED;
        if (!change.isCreation()) {
            this.nameBefore = change.before().name();
            this.activeBefore = change.before().active();
        }
        this.nameAfter = change.after().name();
        this.activeAfter = change.after().active();
        this.changedBy = change.changedBy();
        this.changedAt = change.changedAt();
    }
}
