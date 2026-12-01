package com.kuador.platodo.api.complexes.application.port.out;

import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** Which complex the request resolved, as Tenancy registered it. */
public interface ComplexIdentity {

    TenantId tenant();

    /** The current subdomain, which names the complex in the catalog and in the URLs of its photos. */
    String subdomain();
}
