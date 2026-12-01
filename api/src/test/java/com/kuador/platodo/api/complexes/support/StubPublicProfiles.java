package com.kuador.platodo.api.complexes.support;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** The public profile saved by the test, per tenant. */
public final class StubPublicProfiles implements PublicProfiles {

    private final TenantKeyed<AtomicReference<PublicProfile>> profiles =
            new TenantKeyed<>(tenant -> new AtomicReference<>());

    public void save(TenantId tenant, PublicProfile profile) {
        profiles.of(tenant).set(profile);
    }

    public void save(PublicProfile profile) {
        save(TenantKeyed.UNSCOPED, profile);
    }

    /** Forgets everything given so far, for a test context shared by several tests. */
    public void clear() {
        profiles.clear();
    }

    @Override
    public Optional<PublicProfile> current() {
        return Optional.ofNullable(profiles.ofCurrentScope().get());
    }
}
