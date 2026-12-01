package com.kuador.platodo.api.complexes.infrastructure.persistence.global;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.CatalogEntry;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.HourlyPriceRange;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Row of {@code global.complex_catalog} (migrations V10 and V14). The lifecycle owns {@code active} and the subdomain;
 * the public profile owns the rest. {@code visible} is a column the database computes from both and is not mapped.
 */
@Entity
@Table(name = "complex_catalog")
class ComplexCatalogEntity {

    @Id
    @Column(name = "tenant_id")
    private UUID tenantId;
    @Column(nullable = false)
    private String subdomain;
    @Column(name = "display_name", nullable = false)
    private String displayName;
    private String address;
    private BigDecimal latitude;
    private BigDecimal longitude;
    @Column(name = "city_id")
    private UUID cityId;
    @Column(name = "zone_id")
    private UUID zoneId;
    @Column(name = "min_price_cents")
    private Long minPriceCents;
    @Column(name = "max_price_cents")
    private Long maxPriceCents;
    @Column(name = "cover_photo_url")
    private String coverPhotoUrl;
    @Column(name = "profile_complete", nullable = false)
    private boolean profileComplete;
    @Column(nullable = false)
    private boolean active;
    @Column(name = "profile_changed_at")
    private Instant profileChangedAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ComplexCatalogEntity() {
    }

    /** First row of a complex that becomes active before it has a public profile. */
    static ComplexCatalogEntity listed(CatalogEntry entry, Instant at) {
        ComplexCatalogEntity row = new ComplexCatalogEntity();
        row.tenantId = entry.tenantId();
        row.displayName = entry.displayName();
        row.show(entry, at);
        return row;
    }

    /**
     * First row of a complex whose profile arrives before the lifecycle listed it: not active until Tenancy says so.
     * Until the profile has a name, the subdomain stands in for it (the row is not visible without a name anyway).
     */
    static ComplexCatalogEntity fromProfile(PublicProfileChanged profile, Instant at) {
        ComplexCatalogEntity row = new ComplexCatalogEntity();
        row.tenantId = UUID.fromString(profile.tenantId().value());
        row.subdomain = profile.subdomain();
        row.displayName = profile.subdomain();
        row.applyProfile(profile, at);
        return row;
    }

    /** Active and at its current subdomain. The name of the tenant applies only while there is no public profile. */
    void show(CatalogEntry entry, Instant at) {
        this.subdomain = entry.subdomain();
        if (profileChangedAt == null) {
            this.displayName = entry.displayName();
        }
        this.active = true;
        this.updatedAt = at;
    }

    void hide(Instant at) {
        this.active = false;
        this.updatedAt = at;
    }

    void changeSubdomain(String newSubdomain, Instant at) {
        this.subdomain = newSubdomain;
        this.updatedAt = at;
    }

    /** Replaces the profile columns, unless a newer snapshot is already applied. */
    void applyProfile(PublicProfileChanged profile, Instant at) {
        if (profileChangedAt != null && profile.occurredAt().isBefore(profileChangedAt)) {
            return;
        }
        if (profile.name() != null) {
            this.displayName = profile.name();
        }
        this.address = profile.address();
        GeoPoint point = profile.location();
        this.latitude = point == null ? null : point.latitude();
        this.longitude = point == null ? null : point.longitude();
        this.cityId = profile.cityId();
        this.zoneId = profile.zoneId();
        HourlyPriceRange prices = profile.hourlyPrices();
        this.minPriceCents = prices == null ? null : prices.minCents();
        this.maxPriceCents = prices == null ? null : prices.maxCents();
        URI coverPhoto = profile.coverPhotoUrl();
        this.coverPhotoUrl = coverPhoto == null ? null : coverPhoto.toString();
        this.profileComplete = profile.complete();
        this.profileChangedAt = profile.occurredAt();
        this.updatedAt = at;
    }
}
