package com.kuador.platodo.api.complexes.application.search;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.ZoneSuggestionCatalog;
import com.kuador.platodo.api.complexes.application.port.out.ZoneSuggestionCatalog.ZoneSuggestion;
import com.kuador.platodo.api.complexes.domain.search.ZoneSearchText;
import com.kuador.platodo.api.locations.domain.LocationSearchText;

/**
 * Operation {@code suggestZones} (criteria 4 and 5 of PLATODO-97): at most 8 zones of the catalog for what the player
 * typed. The text is normalized exactly as Locations stores {@code search_name} (D6), so «inaq» finds «Iñaquito». No
 * match is an empty list: free text is never searched.
 */
public final class SuggestZones {

    private final ZoneSuggestionCatalog catalog;

    public SuggestZones(ZoneSuggestionCatalog catalog) {
        this.catalog = catalog;
    }

    public List<ZoneSuggestion> suggest(ZoneSearchText text) {
        return catalog.suggest(LocationSearchText.normalize(text.value()), ZoneSearchText.MAX_SUGGESTIONS);
    }
}
