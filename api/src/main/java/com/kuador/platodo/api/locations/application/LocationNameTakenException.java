package com.kuador.platodo.api.locations.application;

/** The name is already used in the country (city) or in the city (zone). */
public final class LocationNameTakenException extends RuntimeException {

    public LocationNameTakenException() {
        super("The name is already used in the country (city) or in the city (zone).");
    }
}
