package com.kuador.platodo.api.complexes.infrastructure.failclosed;

import java.util.Optional;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles;

/**
 * Used until the public profile (PLATODO-143) is stored: no complex has a saved profile, so the public detail shows
 * only the registration name.
 */
public class UnsavedPublicProfiles implements PublicProfiles {

    @Override
    public Optional<PublicProfile> current() {
        return Optional.empty();
    }
}
