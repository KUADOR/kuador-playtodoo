package com.kuador.platodo.api.complexes.application.search;

import java.util.UUID;

/** The zone does not exist, or it or its city is inactive, so it cannot be searched. */
public class ZoneNotOfferedException extends RuntimeException {

    public ZoneNotOfferedException(UUID zoneId) {
        super("Zone " + zoneId + " is not offered to the search");
    }
}
