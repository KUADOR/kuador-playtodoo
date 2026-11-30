package com.kuador.platodo.api.locations.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A city of the location catalog: a canton of Ecuador (D12). It is never deleted, only deactivated (D20).
 *
 * @param countryCode ISO 3166-1 alpha-2; only Ecuador in the MVP
 * @param dpaCode     4-digit DPA code of INEC; null for a city Kuador adds without one
 */
public record City(UUID id, String name, String countryCode, String dpaCode, boolean active) {

    /** The only country of the MVP. */
    public static final String ECUADOR = "EC";

    private static final int DPA_CODE_DIGITS = 4;

    public City {
        Objects.requireNonNull(id, "id");
        name = LocationName.clean(name);
        if (!ECUADOR.equals(countryCode)) {
            throw new InvalidLocationException("countryCode must be " + ECUADOR);
        }
        dpaCode = LocationName.checkDpaCode(dpaCode, DPA_CODE_DIGITS);
    }

    /** A new city starts active. */
    public static City create(UUID id, String name, String countryCode, String dpaCode) {
        return new City(id, name, countryCode, dpaCode, true);
    }

    /** The city renamed and with {@code newActive}; country and DPA code do not change. */
    public City change(String newName, boolean newActive) {
        return new City(id, newName, countryCode, dpaCode, newActive);
    }

    public String searchName() {
        return LocationSearchText.normalize(name);
    }
}
