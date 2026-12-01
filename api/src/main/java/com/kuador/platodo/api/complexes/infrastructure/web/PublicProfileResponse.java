package com.kuador.platodo.api.complexes.infrastructure.web;

import java.math.BigDecimal;
import java.util.List;

import com.kuador.platodo.api.complexes.application.PublicProfileView;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.profile.MissingProfileItem;
import com.kuador.platodo.api.complexes.infrastructure.web.PublicComplexResponse.LocationRefResponse;

/** {@code PublicProfile} schema of {@code contracts/public-complexes.openapi.yaml}. */
record PublicProfileResponse(
        String name,
        String address,
        String neighborhood,
        BigDecimal latitude,
        BigDecimal longitude,
        LocationRefResponse city,
        LocationRefResponse zone,
        boolean complete,
        List<MissingProfileItem> missing,
        boolean visibleInSearch) {

    static PublicProfileResponse of(PublicProfileView view) {
        GeoPoint location = view.location();
        return new PublicProfileResponse(
                view.name(),
                view.address(),
                view.neighborhood(),
                location == null ? null : location.latitude(),
                location == null ? null : location.longitude(),
                LocationRefResponse.of(view.city()),
                LocationRefResponse.of(view.zone()),
                view.complete(),
                view.missing(),
                view.visibleInSearch());
    }
}
