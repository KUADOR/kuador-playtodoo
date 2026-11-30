package com.kuador.platodo.api.complexes.application;

import java.util.UUID;

/** There is no active court with this id in the resolved complex. */
public class CourtNotFoundException extends RuntimeException {

    public CourtNotFoundException(UUID courtId) {
        super("No active court " + courtId + " in the resolved complex");
    }
}
