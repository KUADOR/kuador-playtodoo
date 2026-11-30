package com.kuador.platodo.api.locations.application;

/** No city with this id (public reads: no active city). */
public final class CityNotFoundException extends RuntimeException {

    public CityNotFoundException() {
        super("No city with this id (public reads: no active city).");
    }
}
