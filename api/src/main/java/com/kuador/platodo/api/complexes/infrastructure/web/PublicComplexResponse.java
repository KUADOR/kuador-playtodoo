package com.kuador.platodo.api.complexes.infrastructure.web;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.IntStream;

import com.kuador.platodo.api.complexes.application.PublicComplexDetail;
import com.kuador.platodo.api.complexes.application.port.out.PublicCourts.PublicCourt;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/** {@code PublicComplex} schema of {@code contracts/public-complexes.openapi.yaml}. */
record PublicComplexResponse(
        String name,
        String address,
        String neighborhood,
        LocationRefResponse city,
        LocationRefResponse zone,
        BigDecimal latitude,
        BigDecimal longitude,
        String timeZone,
        List<PhotoResponse> photos,
        List<PublicCourtResponse> courts) {

    /** Prices of the MVP are in US dollars (Ecuador). */
    static final String CURRENCY = "USD";

    /** @param photoUrl public URL of a photo of this complex, from its id */
    static PublicComplexResponse of(PublicComplexDetail detail, Function<UUID, String> photoUrl) {
        GeoPoint location = detail.location();
        return new PublicComplexResponse(
                detail.name(),
                detail.address(),
                detail.neighborhood(),
                LocationRefResponse.of(detail.city()),
                LocationRefResponse.of(detail.zone()),
                location == null ? null : location.latitude(),
                location == null ? null : location.longitude(),
                detail.timeZone().getId(),
                photosOf(detail.photoIds(), photoUrl),
                detail.courts().stream().map(PublicCourtResponse::of).toList());
    }

    private static List<PhotoResponse> photosOf(List<UUID> coverFirst, Function<UUID, String> photoUrl) {
        return IntStream.range(0, coverFirst.size())
                .mapToObj(index -> {
                    UUID id = coverFirst.get(index);
                    return new PhotoResponse(id, photoUrl.apply(id), index == 0);
                })
                .toList();
    }

    record LocationRefResponse(UUID id, String name) {

        static LocationRefResponse of(LocationName location) {
            return location == null ? null : new LocationRefResponse(location.id(), location.name());
        }
    }

    record PhotoResponse(UUID id, String url, boolean cover) {
    }

    record PublicCourtResponse(UUID id, String name, Long pricePerHourCents, String currency) {

        static PublicCourtResponse of(PublicCourt court) {
            return new PublicCourtResponse(court.id(), court.name(), court.pricePerHourCents(), CURRENCY);
        }
    }
}
