package com.kuador.platodo.api.complexes.application.port.out;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/**
 * Public profile of the active tenant (name, address, location and photos), owned by the public profile of
 * PLATODO-143. The public detail only reads it.
 */
public interface PublicProfiles {

    /** The saved profile; empty while the owner has saved none. */
    Optional<PublicProfile> current();

    /**
     * What the owner saved. Every field but the photos may be null while the profile is incomplete.
     *
     * @param location point marked on the map
     * @param photoIds ids of the photos, cover first, then in the order chosen by the owner
     */
    record PublicProfile(
            String name,
            String address,
            String neighborhood,
            GeoPoint location,
            LocationName city,
            LocationName zone,
            List<UUID> photoIds) {

        public PublicProfile {
            photoIds = List.copyOf(photoIds);
        }
    }

    /** A city or zone of the locations catalog with its current name. */
    record LocationName(UUID id, String name) {

        public LocationName {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
        }
    }
}
