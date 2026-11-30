package com.kuador.platodo.api.locations.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Audit entry of a change Kuador made to the catalog from the backoffice: who, when, which city or zone, and its name
 * and state before and after.
 *
 * @param before null for a creation
 */
public record LocationChange(UUID id, Kind kind, UUID locationId, State before, State after, UUID changedBy,
        Instant changedAt) {

    public LocationChange {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(locationId, "locationId");
        Objects.requireNonNull(after, "after");
        Objects.requireNonNull(changedBy, "changedBy");
        Objects.requireNonNull(changedAt, "changedAt");
    }

    public static LocationChange of(City before, City after, UUID changedBy, Instant changedAt) {
        return new LocationChange(UUID.randomUUID(), Kind.CITY, after.id(), State.of(before), State.of(after),
                changedBy, changedAt);
    }

    public static LocationChange of(Zone before, Zone after, UUID changedBy, Instant changedAt) {
        return new LocationChange(UUID.randomUUID(), Kind.ZONE, after.id(), State.of(before), State.of(after),
                changedBy, changedAt);
    }

    public boolean isCreation() {
        return before == null;
    }

    public enum Kind {
        CITY,
        ZONE
    }

    /** What an administrator can change of a city or zone. */
    public record State(String name, boolean active) {

        public State {
            Objects.requireNonNull(name, "name");
        }

        private static State of(City city) {
            return city == null ? null : new State(city.name(), city.active());
        }

        private static State of(Zone zone) {
            return zone == null ? null : new State(zone.name(), zone.active());
        }
    }
}
