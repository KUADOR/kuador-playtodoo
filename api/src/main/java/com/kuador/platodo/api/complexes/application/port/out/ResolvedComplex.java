package com.kuador.platodo.api.complexes.application.port.out;

/** The complex resolved from the host of the request, as Tenancy registered it. */
public interface ResolvedComplex {

    /** The name given at registration, shown while the public profile has none. */
    String displayName();

    /**
     * Whether the complex operates. Only Kuador support reaches a suspended or archived complex (ADR-020); its public
     * data must answer as for anybody else.
     */
    boolean isActive();
}
