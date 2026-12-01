package com.kuador.platodo.api.complexes.application.search;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.CatalogCard;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;

/** A page of the visible complexes of a zone; {@code total} counts all of them. */
public record ZoneComplexes(ResultPage page, long total, List<CatalogCard> complexes) {
}
