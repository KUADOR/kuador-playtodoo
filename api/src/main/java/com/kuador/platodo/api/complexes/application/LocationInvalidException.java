package com.kuador.platodo.api.complexes.application;

/** The city or zone of a profile is unknown, inactive, or the zone does not belong to the city. */
public class LocationInvalidException extends RuntimeException {

    public LocationInvalidException() {
        super("The city or the zone is unknown or inactive, or the zone does not belong to the city");
    }
}
