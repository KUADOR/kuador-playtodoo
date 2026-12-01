package com.kuador.platodo.api.complexes.support;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;

/**
 * Test data kept per tenant, so a double answers only what was given for the tenant of the open scope, like the
 * real adapters on the tenant schema. Without a scope (use case tests) it uses {@link #UNSCOPED}.
 */
final class TenantKeyed<T> {

    static final TenantId UNSCOPED = new TenantId("unscoped");

    private final Map<TenantId, T> byTenant = new ConcurrentHashMap<>();
    private final Function<TenantId, T> empty;

    TenantKeyed(Function<TenantId, T> empty) {
        this.empty = empty;
    }

    T of(TenantId tenant) {
        return byTenant.computeIfAbsent(tenant, empty);
    }

    void clear() {
        byTenant.clear();
    }

    T ofCurrentScope() {
        return of(TenantScope.current().orElse(UNSCOPED));
    }
}
