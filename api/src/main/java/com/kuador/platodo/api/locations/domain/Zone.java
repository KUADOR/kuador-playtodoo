package com.kuador.platodo.api.locations.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * A zone of the location catalog: an urban or rural parish of Ecuador that belongs to one city (D12, D22). It is never
 * deleted, only deactivated (D20).
 *
 * @param dpaCode 6-digit DPA code of INEC; null for a zone Kuador adds without one
 */
public record Zone(UUID id, UUID cityId, String name, ZoneType type, String dpaCode, boolean active) {

    private static final int DPA_CODE_DIGITS = 6;

    public Zone {
        Objects.requireNonNull(id, "id");
        if (cityId == null) {
            throw new InvalidLocationException("cityId is required");
        }
        if (type == null) {
            throw new InvalidLocationException("type is required");
        }
        name = LocationName.clean(name);
        dpaCode = LocationName.checkDpaCode(dpaCode, DPA_CODE_DIGITS);
    }

    /** A new zone starts active. */
    public static Zone create(UUID id, UUID cityId, String name, ZoneType type, String dpaCode) {
        return new Zone(id, cityId, name, type, dpaCode, true);
    }

    /** The zone renamed and with {@code newActive}; city, type and DPA code do not change. */
    public Zone change(String newName, boolean newActive) {
        return new Zone(id, cityId, newName, type, dpaCode, newActive);
    }

    public String searchName() {
        return LocationSearchText.normalize(name);
    }
}
