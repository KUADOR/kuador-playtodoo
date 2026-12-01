package com.kuador.platodo.api.complexes.application.port.out;

import java.math.BigDecimal;
import java.util.List;

import com.kuador.platodo.api.complexes.domain.search.ResultPage;
import com.kuador.platodo.api.complexes.domain.search.SearchPoint;

/**
 * Visible complexes around a point, from the global catalog only (ADR-008): it never reads a tenant schema. Distances
 * are great-circle distances in kilometers.
 */
public interface NearbyComplexCatalog {

    long countVisibleWithin(SearchPoint center, int radiusKm);

    /** One page of the visible complexes within the radius, by ascending distance and then by subdomain. */
    List<NearbyCard> visibleWithin(SearchPoint center, int radiusKm, ResultPage page);

    /** @param distanceKm distance from the center, rounded to two decimals */
    record NearbyCard(CatalogCard card, BigDecimal distanceKm) {
    }
}
