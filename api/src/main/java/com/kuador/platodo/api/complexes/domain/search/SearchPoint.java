package com.kuador.platodo.api.complexes.domain.search;

/**
 * Where the player is, in decimal degrees. It is used for one query only and never stored nor logged (ADR-008, D11),
 * so it has no readable {@code toString} with the coordinates.
 */
public record SearchPoint(double latitude, double longitude) {

    private static final double MAX_LATITUDE = 90;
    private static final double MAX_LONGITUDE = 180;

    /** @throws InvalidSearchException if a coordinate is out of range or not a number */
    public SearchPoint {
        if (!(Math.abs(latitude) <= MAX_LATITUDE)) {
            throw new InvalidSearchException("`lat` must be between -90 and 90.");
        }
        if (!(Math.abs(longitude) <= MAX_LONGITUDE)) {
            throw new InvalidSearchException("`lon` must be between -180 and 180.");
        }
    }

    @Override
    public String toString() {
        return "SearchPoint[redacted]";
    }
}
