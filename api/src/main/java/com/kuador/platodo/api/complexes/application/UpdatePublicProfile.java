package com.kuador.platodo.api.complexes.application;

import java.time.Clock;
import java.util.UUID;

import org.springframework.transaction.support.TransactionOperations;

import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog;
import com.kuador.platodo.api.complexes.application.port.out.LocationCatalog.Placement;
import com.kuador.platodo.api.complexes.application.port.out.ProfileEditors;
import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;
import com.kuador.platodo.api.complexes.domain.profile.InvalidProfileException;

/**
 * The owner replaces the public data and location of the complex (criteria 8 and 16 of PLATODO-97). City and zone
 * must be active entries of the location catalog and the zone must belong to the city; no reverse geocoding is used.
 * The new snapshot is published in the same transaction, so the catalog sees it only after the commit.
 */
public final class UpdatePublicProfile {

    /** What the owner sends; {@code neighborhood} is optional. */
    public record Command(String name, String address, String neighborhood, GeoPoint location, UUID cityId,
            UUID zoneId) {
    }

    private final ProfileEditors editors;
    private final LocationCatalog locations;
    private final ProfileStore profiles;
    private final ProfileChangePublisher publisher;
    private final PublicProfileReader reader;
    private final TransactionOperations transactions;
    private final Clock clock;

    public UpdatePublicProfile(ProfileEditors editors, LocationCatalog locations, ProfileStore profiles,
            ProfileChangePublisher publisher, PublicProfileReader reader, TransactionOperations transactions,
            Clock clock) {
        this.editors = editors;
        this.locations = locations;
        this.profiles = profiles;
        this.publisher = publisher;
        this.reader = reader;
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * @return the profile after the change
     * @throws ProfileEditorNotAuthenticatedException if there is no authenticated user
     * @throws ProfileEditorForbiddenException        unless the user is the owner
     * @throws InvalidProfileException                if a field breaks its rule
     * @throws LocationInvalidException               if city or zone are unknown, inactive or not related
     */
    public PublicProfileView update(Command command) {
        editors.requireOwner();
        ComplexProfile profile = new ComplexProfile(command.name(), command.address(), command.neighborhood(),
                command.location(), command.cityId(), command.zoneId());
        locations.find(profile.cityId(), profile.zoneId())
                .filter(Placement::selectable)
                .orElseThrow(LocationInvalidException::new);
        transactions.executeWithoutResult(transaction -> {
            profiles.save(profile, clock.instant());
            publisher.publishCurrent();
        });
        return reader.view();
    }
}
