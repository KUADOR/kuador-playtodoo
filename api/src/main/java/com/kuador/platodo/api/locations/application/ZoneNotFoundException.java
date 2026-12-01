package com.kuador.platodo.api.locations.application;

/** No zone with this id. */
public final class ZoneNotFoundException extends RuntimeException {

    public ZoneNotFoundException() {
        super("No zone with this id.");
    }
}
