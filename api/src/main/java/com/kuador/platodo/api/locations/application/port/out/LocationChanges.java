package com.kuador.platodo.api.locations.application.port.out;

import com.kuador.platodo.api.locations.domain.LocationChange;

/**
 * Audit of the catalog ({@code global.location_change}). Joins the global transaction of the change it records, so a
 * change is never applied without its audit entry.
 */
public interface LocationChanges {

    void record(LocationChange change);
}
