package com.kuador.platodo.api.complexes.domain.search;

/**
 * Latitude and longitude ranges that contain every point within a radius of a center (ADR-008, D3). The search filters
 * by this box first, so the index on the catalog point discards most complexes before the exact distance is computed.
 * Near a pole or across the antimeridian the longitude range falls back to the whole circle: still correct, only wider.
 */
public record BoundingBox(double minLatitude, double maxLatitude, double minLongitude, double maxLongitude) {

    /**
     * Length of one degree on the sphere of the distance (about 111.2 km), rounded down so that the box is slightly
     * larger than the circle and never cuts it.
     */
    private static final double KM_PER_DEGREE = 110.5;
    private static final double MAX_LATITUDE = 90;
    private static final double MAX_LONGITUDE = 180;

    public static BoundingBox around(SearchPoint center, double radiusKm) {
        double latitudeDelta = radiusKm / KM_PER_DEGREE;
        double minLatitude = Math.max(-MAX_LATITUDE, center.latitude() - latitudeDelta);
        double maxLatitude = Math.min(MAX_LATITUDE, center.latitude() + latitudeDelta);
        double widestLatitude = Math.max(Math.abs(minLatitude), Math.abs(maxLatitude));
        double kmPerLongitudeDegree = KM_PER_DEGREE * Math.cos(Math.toRadians(widestLatitude));
        double longitudeDelta = kmPerLongitudeDegree <= 0 ? MAX_LONGITUDE : radiusKm / kmPerLongitudeDegree;
        double minLongitude = center.longitude() - longitudeDelta;
        double maxLongitude = center.longitude() + longitudeDelta;
        if (minLongitude < -MAX_LONGITUDE || maxLongitude > MAX_LONGITUDE) {
            return new BoundingBox(minLatitude, maxLatitude, -MAX_LONGITUDE, MAX_LONGITUDE);
        }
        return new BoundingBox(minLatitude, maxLatitude, minLongitude, maxLongitude);
    }
}
