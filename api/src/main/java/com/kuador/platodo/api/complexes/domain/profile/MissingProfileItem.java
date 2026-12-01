package com.kuador.platodo.api.complexes.domain.profile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/**
 * What a public profile lacks to appear in the search (D13 of ADR-008): a complex is complete with a name, an address,
 * a point, a zone and at least one photo. {@code app} shows the missing items in Spanish (criterion 9 of PLATODO-97).
 */
public enum MissingProfileItem {

    NAME,
    ADDRESS,
    LOCATION_POINT,
    ZONE,
    PHOTO;

    /** The missing items in the order of this enum; empty when the profile is complete. */
    public static List<MissingProfileItem> of(String name, String address, GeoPoint location, UUID zoneId,
            boolean hasPhoto) {
        List<MissingProfileItem> missing = new ArrayList<>();
        if (isBlank(name)) {
            missing.add(NAME);
        }
        if (isBlank(address)) {
            missing.add(ADDRESS);
        }
        if (location == null) {
            missing.add(LOCATION_POINT);
        }
        if (zoneId == null) {
            missing.add(ZONE);
        }
        if (!hasPhoto) {
            missing.add(PHOTO);
        }
        return List.copyOf(missing);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
