package com.kuador.platodo.api.complexes.infrastructure.web;

import java.math.BigDecimal;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.UpdatePublicProfile;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/**
 * {@code UpdatePublicProfileRequest} schema. A missing field or a coordinate out of range is a malformed request
 * ({@code 400}); the rules of each text field are checked by the profile ({@code 422}).
 */
record UpdatePublicProfileRequest(String name, String address, String neighborhood, BigDecimal latitude,
        BigDecimal longitude, UUID cityId, UUID zoneId) {

    /** @throws InvalidPublicProfileRequestException if a required field is missing or a coordinate is out of range */
    UpdatePublicProfile.Command toCommand() {
        requirePresent("name", name);
        requirePresent("address", address);
        requirePresent("latitude", latitude);
        requirePresent("longitude", longitude);
        requirePresent("cityId", cityId);
        requirePresent("zoneId", zoneId);
        return new UpdatePublicProfile.Command(name, address, neighborhood, point(), cityId, zoneId);
    }

    private GeoPoint point() {
        try {
            return new GeoPoint(latitude, longitude);
        } catch (IllegalArgumentException outOfRange) {
            throw new InvalidPublicProfileRequestException("`latitude` or `longitude` is out of range.");
        }
    }

    private static void requirePresent(String field, Object value) {
        if (value == null) {
            throw new InvalidPublicProfileRequestException("`" + field + "` is required.");
        }
    }
}
