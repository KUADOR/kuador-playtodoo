package com.kuador.platodo.api.complexes.domain.event;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/**
 * The public data of a complex changed (ADR-008): name, address, point, city and zone, photos or court prices.
 * Published by Complexes and courts inside the transaction of its tenant schema and consumed after the commit by the
 * catalog sync, which upserts the global {@code complex_catalog} row of {@code tenantId}. It is a full snapshot, so
 * delivering it twice leaves the same row. City and zone travel as ids only: their names are read with a join in the
 * global schema, so a rename by Kuador needs no event. Carries no personal data.
 *
 * @param name         commercial name; null while the profile has none
 * @param address      exact address as written by the owner; null while missing
 * @param location     point marked on the map; null while missing
 * @param cityId       city (canton) of the location catalog; null while missing
 * @param zoneId       zone (urban or rural parish) of the location catalog; null while missing
 * @param hourlyPrices lowest and highest price per hour of the active courts; null when no court has a price
 * @param coverPhotoUrl public URL of the cover photo on the host of the complex; null while it has no photo
 * @param complete     name, address, point, zone and a photo are present; the catalog lists only complete and active
 *                     complexes
 */
public record PublicProfileChanged(
        TenantId tenantId,
        String subdomain,
        String name,
        String address,
        GeoPoint location,
        UUID cityId,
        UUID zoneId,
        HourlyPriceRange hourlyPrices,
        URI coverPhotoUrl,
        boolean complete,
        Instant occurredAt) {

    public PublicProfileChanged {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(subdomain, "subdomain");
        Objects.requireNonNull(occurredAt, "occurredAt");
        if (complete && !hasEveryRequiredItem(name, address, location, zoneId, coverPhotoUrl)) {
            throw new IllegalArgumentException(
                    "A complete profile has a name, an address, a point, a zone and a cover photo");
        }
    }

    private static boolean hasEveryRequiredItem(String name, String address, GeoPoint location, UUID zoneId,
            URI coverPhotoUrl) {
        return name != null && address != null && location != null && zoneId != null && coverPhotoUrl != null;
    }

    /** A point in decimal degrees (WGS 84), as stored in the catalog with 6 decimals. */
    public record GeoPoint(BigDecimal latitude, BigDecimal longitude) {

        private static final BigDecimal MAX_LATITUDE = BigDecimal.valueOf(90);
        private static final BigDecimal MAX_LONGITUDE = BigDecimal.valueOf(180);

        public GeoPoint {
            Objects.requireNonNull(latitude, "latitude");
            Objects.requireNonNull(longitude, "longitude");
            if (latitude.abs().compareTo(MAX_LATITUDE) > 0) {
                throw new IllegalArgumentException("Latitude out of range: " + latitude);
            }
            if (longitude.abs().compareTo(MAX_LONGITUDE) > 0) {
                throw new IllegalArgumentException("Longitude out of range: " + longitude);
            }
        }
    }

    /** Price per hour of the active courts, in cents of USD; both ends are equal when every court costs the same. */
    public record HourlyPriceRange(long minCents, long maxCents) {

        public HourlyPriceRange {
            if (minCents < 0) {
                throw new IllegalArgumentException("A price cannot be negative: " + minCents);
            }
            if (minCents > maxCents) {
                throw new IllegalArgumentException("The lowest price exceeds the highest: " + minCents + " > " + maxCents);
            }
        }
    }
}
