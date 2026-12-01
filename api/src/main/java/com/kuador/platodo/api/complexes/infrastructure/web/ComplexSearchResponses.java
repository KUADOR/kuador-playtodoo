package com.kuador.platodo.api.complexes.infrastructure.web;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.CatalogCard;
import com.kuador.platodo.api.complexes.application.port.out.NearbyComplexCatalog.NearbyCard;
import com.kuador.platodo.api.complexes.application.port.out.ZoneSuggestionCatalog.ZoneSuggestion;
import com.kuador.platodo.api.complexes.application.search.NearbyComplexes;
import com.kuador.platodo.api.complexes.application.search.ZoneComplexes;

/**
 * Schemas {@code NearbyComplexesPage} and {@code ZoneComplexesPage} of {@code contracts/public-complexes.openapi.yaml},
 * and {@code ZoneSuggestions} of {@code contracts/locations.openapi.yaml}.
 */
final class ComplexSearchResponses {

    private ComplexSearchResponses() {
    }

    record NearbyComplexesPage(int radiusKm, boolean radiusExpanded, int page, int size, long total,
            List<NearbyComplexCard> complexes) {

        static NearbyComplexesPage of(NearbyComplexes result) {
            return new NearbyComplexesPage(result.radius().km(), result.radius().expanded(), result.page().number(),
                    result.page().size(), result.total(),
                    result.complexes().stream().map(NearbyComplexCard::of).toList());
        }
    }

    record NearbyComplexCard(String subdomain, String name, String address, String cityName, String zoneName,
            BigDecimal distanceKm, Long minPricePerHourCents, Long maxPricePerHourCents, String currency,
            URI coverPhotoUrl) {

        static NearbyComplexCard of(NearbyCard nearby) {
            CatalogCard card = nearby.card();
            return new NearbyComplexCard(card.subdomain(), card.name(), card.address(), card.cityName(),
                    card.zoneName(), nearby.distanceKm(), card.minPricePerHourCents(), card.maxPricePerHourCents(),
                    PublicComplexResponse.CURRENCY, card.coverPhotoUrl());
        }
    }

    record ZoneComplexesPage(int page, int size, long total, List<ComplexCard> complexes) {

        static ZoneComplexesPage of(ZoneComplexes result) {
            return new ZoneComplexesPage(result.page().number(), result.page().size(), result.total(),
                    result.complexes().stream().map(ComplexCard::of).toList());
        }
    }

    record ComplexCard(String subdomain, String name, String address, String cityName, String zoneName,
            Long minPricePerHourCents, Long maxPricePerHourCents, String currency, URI coverPhotoUrl) {

        static ComplexCard of(CatalogCard card) {
            return new ComplexCard(card.subdomain(), card.name(), card.address(), card.cityName(), card.zoneName(),
                    card.minPricePerHourCents(), card.maxPricePerHourCents(), PublicComplexResponse.CURRENCY,
                    card.coverPhotoUrl());
        }
    }

    record ZoneSuggestions(List<ZoneSuggestionResponse> suggestions) {

        static ZoneSuggestions of(List<ZoneSuggestion> suggestions) {
            return new ZoneSuggestions(suggestions.stream().map(ZoneSuggestionResponse::of).toList());
        }
    }

    /** @param label zone and city as shown to the player, for example «Iñaquito, Quito» */
    record ZoneSuggestionResponse(UUID zoneId, UUID cityId, String label) {

        private static final String LABEL_SEPARATOR = ", ";

        static ZoneSuggestionResponse of(ZoneSuggestion suggestion) {
            return new ZoneSuggestionResponse(suggestion.zoneId(), suggestion.cityId(),
                    suggestion.zoneName() + LABEL_SEPARATOR + suggestion.cityName());
        }
    }
}
