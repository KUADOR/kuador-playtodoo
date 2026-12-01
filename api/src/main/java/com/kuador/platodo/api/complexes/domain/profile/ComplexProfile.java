package com.kuador.platodo.api.complexes.domain.profile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/**
 * The public data and location the owner of a complex saves (D12 of ADR-008): the point keeps latitude and longitude
 * only, rounded to the {@value #COORDINATE_DECIMALS} decimals of the catalog, and city and zone are ids of the
 * location catalog, checked by the application. No reverse geocoding is used.
 *
 * @param neighborhood optional free text shown next to the zone; never used to search
 */
public record ComplexProfile(String name, String address, String neighborhood, GeoPoint location, UUID cityId,
        UUID zoneId) {

    public static final int NAME_MAX_LENGTH = 120;
    public static final int ADDRESS_MAX_LENGTH = 200;
    public static final int NEIGHBORHOOD_MAX_LENGTH = 80;
    public static final int COORDINATE_DECIMALS = 6;

    /** @throws InvalidProfileException if a field breaks its rule */
    public ComplexProfile {
        name = required("name", name, NAME_MAX_LENGTH);
        address = required("address", address, ADDRESS_MAX_LENGTH);
        neighborhood = optional("neighborhood", neighborhood, NEIGHBORHOOD_MAX_LENGTH);
        location = rounded(requireNonNull("location", location));
        requireNonNull("cityId", cityId);
        requireNonNull("zoneId", zoneId);
    }

    private static String required(String field, String text, int maxLength) {
        String cleaned = optional(field, text, maxLength);
        if (cleaned == null) {
            throw new InvalidProfileException("`" + field + "` must not be blank.");
        }
        return cleaned;
    }

    /** Trimmed; null when null or blank. */
    private static String optional(String field, String text, int maxLength) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.strip();
        if (trimmed.length() > maxLength) {
            throw new InvalidProfileException("`" + field + "` must have at most " + maxLength + " characters.");
        }
        return trimmed;
    }

    private static <T> T requireNonNull(String field, T value) {
        if (value == null) {
            throw new InvalidProfileException("`" + field + "` is required.");
        }
        return value;
    }

    private static GeoPoint rounded(GeoPoint point) {
        return new GeoPoint(round(point.latitude()), round(point.longitude()));
    }

    private static BigDecimal round(BigDecimal degrees) {
        return degrees.setScale(COORDINATE_DECIMALS, RoundingMode.HALF_UP);
    }
}
