package com.kuador.platodo.api.complexes.application.port.out;

import java.net.URI;

/**
 * Public data of a visible complex as the search lists it, read from the global catalog only (ADR-008, D15, D21).
 *
 * @param minPricePerHourCents cents of USD per hour of the cheapest active court; null while no court has a price
 * @param maxPricePerHourCents cents of USD per hour of the most expensive active court; null with the minimum
 */
public record CatalogCard(String subdomain, String name, String address, String cityName, String zoneName,
        Long minPricePerHourCents, Long maxPricePerHourCents, URI coverPhotoUrl) {
}
