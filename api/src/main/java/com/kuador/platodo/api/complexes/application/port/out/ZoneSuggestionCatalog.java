package com.kuador.platodo.api.complexes.application.port.out;

import java.util.List;
import java.util.UUID;

/** Zones offered as suggestions, from the location catalog and the global catalog of complexes only (ADR-008, D6). */
public interface ZoneSuggestionCatalog {

    /**
     * Active zones of active cities with at least one visible complex whose normalized zone or city name contains
     * {@code normalizedText}: prefix matches first, then the rest, each group by zone and city name.
     *
     * @param normalizedText text in the form of {@code search_name} (lower case, without diacritics)
     */
    List<ZoneSuggestion> suggest(String normalizedText, int limit);

    record ZoneSuggestion(UUID zoneId, UUID cityId, String zoneName, String cityName) {
    }
}
