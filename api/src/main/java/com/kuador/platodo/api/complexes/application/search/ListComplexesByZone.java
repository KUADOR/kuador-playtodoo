package com.kuador.platodo.api.complexes.application.search;

import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.application.port.out.CatalogCard;
import com.kuador.platodo.api.complexes.application.port.out.ZoneComplexCatalog;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;

/**
 * Operation {@code listComplexesByZone} (criterion 4 of PLATODO-97): the visible complexes of the zone the player
 * picked from the suggestions, from the global catalog only.
 */
public final class ListComplexesByZone {

    private final ZoneComplexCatalog catalog;

    public ListComplexesByZone(ZoneComplexCatalog catalog) {
        this.catalog = catalog;
    }

    /** @throws ZoneNotOfferedException if the zone does not exist or it or its city is inactive */
    public ZoneComplexes list(UUID zoneId, ResultPage page) {
        if (!catalog.isOfferedZone(zoneId)) {
            throw new ZoneNotOfferedException(zoneId);
        }
        long total = catalog.countVisibleInZone(zoneId);
        List<CatalogCard> complexes = total > page.offset() ? catalog.visibleInZone(zoneId, page) : List.of();
        return new ZoneComplexes(page, total, complexes);
    }
}
