package com.kuador.platodo.api.complexes.application.port.out;

import java.util.List;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.search.ResultPage;

/** Visible complexes of a zone, from the global catalog only (ADR-008): it never reads a tenant schema. */
public interface ZoneComplexCatalog {

    /** Whether the zone exists and both it and its city are active, so it can be searched. */
    boolean isOfferedZone(UUID zoneId);

    long countVisibleInZone(UUID zoneId);

    /** One page of the visible complexes of the zone, by name and then by subdomain. */
    List<CatalogCard> visibleInZone(UUID zoneId, ResultPage page);
}
