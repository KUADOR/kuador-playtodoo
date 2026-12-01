package com.kuador.platodo.api.complexes.domain;

import java.time.ZoneId;

/**
 * Defaults of every complex until each one can configure its own (decision D14 of ADR-008): the MVP starts in
 * continental Ecuador.
 */
public final class ComplexDefaults {

    public static final ZoneId TIME_ZONE = ZoneId.of("America/Guayaquil");

    private ComplexDefaults() {
    }
}
