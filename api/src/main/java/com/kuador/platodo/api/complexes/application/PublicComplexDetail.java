package com.kuador.platodo.api.complexes.application;

import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.PublicCourts.PublicCourt;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/**
 * What a player sees of a complex without a session. Profile fields are null while the owner has not filled them in.
 *
 * @param photoIds cover first
 * @param courts   active courts, ordered by name
 */
public record PublicComplexDetail(
        String name,
        String address,
        String neighborhood,
        LocationName city,
        LocationName zone,
        GeoPoint location,
        ZoneId timeZone,
        List<UUID> photoIds,
        List<PublicCourt> courts) {

    public PublicComplexDetail {
        photoIds = List.copyOf(photoIds);
        courts = List.copyOf(courts);
    }
}
