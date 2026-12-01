package com.kuador.platodo.api.complexes.application.port.out;

import java.time.Instant;
import java.util.Optional;

import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;

/** The public profile of the active tenant, kept in its own schema. Writes join the transaction of the caller. */
public interface ProfileStore {

    /** Empty while the owner has saved none. */
    Optional<ComplexProfile> find();

    /** Replaces the profile of the active tenant. */
    void save(ComplexProfile profile, Instant at);
}
