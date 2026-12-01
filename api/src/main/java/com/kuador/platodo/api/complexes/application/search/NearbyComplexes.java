package com.kuador.platodo.api.complexes.application.search;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.NearbyComplexCatalog.NearbyCard;
import com.kuador.platodo.api.complexes.domain.search.NearbyRadius;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;

/** A page of the search of nearby complexes; {@code total} counts the visible complexes within the radius used. */
public record NearbyComplexes(NearbyRadius radius, ResultPage page, long total, List<NearbyCard> complexes) {
}
