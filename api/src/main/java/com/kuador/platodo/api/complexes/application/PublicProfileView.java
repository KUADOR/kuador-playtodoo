package com.kuador.platodo.api.complexes.application;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.profile.MissingProfileItem;

/**
 * The public profile as its owner sees it in {@code app}: what is saved and what is missing to appear in the search.
 * Fields are null while the owner has not saved them; the name falls back to the one given at registration.
 *
 * @param visibleInSearch complete and the complex is active, computed from the profile itself and not from the
 *                        catalog, so it does not wait for the catalog to sync
 */
public record PublicProfileView(
        String name,
        String address,
        String neighborhood,
        GeoPoint location,
        LocationName city,
        LocationName zone,
        List<MissingProfileItem> missing,
        boolean visibleInSearch) {

    public PublicProfileView {
        missing = List.copyOf(missing);
    }

    public boolean complete() {
        return missing.isEmpty();
    }
}
