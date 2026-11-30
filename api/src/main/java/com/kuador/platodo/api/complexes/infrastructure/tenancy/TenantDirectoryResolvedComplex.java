package com.kuador.platodo.api.complexes.infrastructure.tenancy;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.ResolvedComplex;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory.TenantProfile;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;
import com.kuador.platodo.api.tenancy.domain.TenantStatus;

/**
 * Adapter of {@link ResolvedComplex} on the global directory of Tenancy, for the tenant of the open scope. Fails
 * closed when no scope is open: there is no default complex.
 */
public class TenantDirectoryResolvedComplex implements ResolvedComplex {

    private final TenantDirectory directory;

    public TenantDirectoryResolvedComplex(TenantDirectory directory) {
        this.directory = directory;
    }

    @Override
    public String displayName() {
        TenantId tenant = TenantScope.require();
        return directory.profiles(List.of(tenant)).stream()
                .findFirst()
                .map(TenantProfile::displayName)
                .orElseThrow(() -> missing(tenant));
    }

    @Override
    public boolean isActive() {
        TenantId tenant = TenantScope.require();
        return directory.find(tenant).orElseThrow(() -> missing(tenant)).status() == TenantStatus.ACTIVE;
    }

    private static IllegalStateException missing(TenantId tenant) {
        return new IllegalStateException("Resolved tenant missing from the directory: " + tenant);
    }
}
