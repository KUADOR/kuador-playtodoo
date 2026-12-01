package com.kuador.platodo.api.complexes.application.search;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.NearbyComplexCatalog;
import com.kuador.platodo.api.complexes.application.port.out.NearbyComplexCatalog.NearbyCard;
import com.kuador.platodo.api.complexes.domain.search.NearbyRadius;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;
import com.kuador.platodo.api.complexes.domain.search.SearchPoint;

/**
 * Operation {@code searchNearbyComplexes} (criteria 1 to 3 of PLATODO-97): visible complexes around the player, from
 * the global catalog only, widening the radius from 10 to 15 km when fewer than 10 are found (D4).
 */
public final class SearchNearbyComplexes {

    private final NearbyComplexCatalog catalog;

    public SearchNearbyComplexes(NearbyComplexCatalog catalog) {
        this.catalog = catalog;
    }

    public NearbyComplexes search(SearchPoint player, ResultPage page) {
        long withinDefault = catalog.countVisibleWithin(player, NearbyRadius.DEFAULT.km());
        NearbyRadius radius = NearbyRadius.forFoundWithinDefault(withinDefault);
        long total = radius.expanded() ? catalog.countVisibleWithin(player, radius.km()) : withinDefault;
        List<NearbyCard> complexes = total > page.offset()
                ? catalog.visibleWithin(player, radius.km(), page)
                : List.of();
        return new NearbyComplexes(radius, page, total, complexes);
    }
}
