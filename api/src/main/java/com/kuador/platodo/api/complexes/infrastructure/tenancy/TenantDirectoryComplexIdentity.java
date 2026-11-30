package com.kuador.platodo.api.complexes.infrastructure.tenancy;

import java.util.List;

import com.kuador.platodo.api.complexes.application.port.out.ComplexIdentity;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory;
import com.kuador.platodo.api.tenancy.application.port.in.TenantDirectory.TenantProfile;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;

/**
 * Adapter of {@link ComplexIdentity} on the global directory of Tenancy, for the tenant of the open scope. Fails
 * closed when no scope is open: there is no default complex.
 */
public final class TenantDirectoryComplexIdentity implements ComplexIdentity {

    private final TenantDirectory directory;

    public TenantDirectoryComplexIdentity(TenantDirectory directory) {
        this.directory = directory;
    }

    @Override
    public TenantId tenant() {
        return TenantScope.require();
    }

    @Override
    public String subdomain() {
        TenantId tenant = TenantScope.require();
        return directory.profiles(List.of(tenant)).stream()
                .findFirst()
                .map(TenantProfile::subdomain)
                .orElseThrow(() -> new IllegalStateException("Resolved tenant missing from the directory: " + tenant));
    }
}
