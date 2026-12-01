package com.kuador.platodo.api.complexes.infrastructure.web;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.kuador.platodo.api.complexes.application.search.ListComplexesByZone;
import com.kuador.platodo.api.complexes.application.search.SearchNearbyComplexes;
import com.kuador.platodo.api.complexes.application.search.SuggestZones;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;
import com.kuador.platodo.api.complexes.domain.search.SearchPoint;
import com.kuador.platodo.api.complexes.domain.search.ZoneSearchText;
import com.kuador.platodo.api.complexes.infrastructure.web.ComplexSearchResponses.NearbyComplexesPage;
import com.kuador.platodo.api.complexes.infrastructure.web.ComplexSearchResponses.ZoneComplexesPage;
import com.kuador.platodo.api.complexes.infrastructure.web.ComplexSearchResponses.ZoneSuggestions;

/**
 * Search of complexes on the global host and without a session (ADR-008): nearby and by zone (tag «Search» of
 * {@code contracts/public-complexes.openapi.yaml}) and zone suggestions ({@code contracts/locations.openapi.yaml}).
 * The player location is never logged.
 */
@RestController
class ComplexSearchController {

    private static final String DEFAULT_PAGE = "" + ResultPage.DEFAULT_NUMBER;
    private static final String DEFAULT_SIZE = "" + ResultPage.DEFAULT_SIZE;

    private final SearchNearbyComplexes searchNearbyComplexes;
    private final ListComplexesByZone listComplexesByZone;
    private final SuggestZones suggestZones;

    ComplexSearchController(SearchNearbyComplexes searchNearbyComplexes, ListComplexesByZone listComplexesByZone,
            SuggestZones suggestZones) {
        this.searchNearbyComplexes = searchNearbyComplexes;
        this.listComplexesByZone = listComplexesByZone;
        this.suggestZones = suggestZones;
    }

    @GetMapping(ComplexSearchPaths.NEARBY)
    NearbyComplexesPage nearby(@RequestParam double lat, @RequestParam double lon,
            @RequestParam(defaultValue = DEFAULT_PAGE) int page, @RequestParam(defaultValue = DEFAULT_SIZE) int size) {
        return NearbyComplexesPage.of(searchNearbyComplexes.search(new SearchPoint(lat, lon), new ResultPage(page, size)));
    }

    @GetMapping(ComplexSearchPaths.BY_ZONE)
    ZoneComplexesPage byZone(@RequestParam UUID zoneId, @RequestParam(defaultValue = DEFAULT_PAGE) int page,
            @RequestParam(defaultValue = DEFAULT_SIZE) int size) {
        return ZoneComplexesPage.of(listComplexesByZone.list(zoneId, new ResultPage(page, size)));
    }

    @GetMapping(ComplexSearchPaths.ZONE_SUGGESTIONS)
    ZoneSuggestions zoneSuggestions(@RequestParam String text) {
        return ZoneSuggestions.of(suggestZones.suggest(new ZoneSearchText(text)));
    }
}
