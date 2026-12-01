package com.kuador.platodo.api.complexes.application.port.out;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;

/**
 * Publishes the public profile of a complex inside the transaction of its change; the catalog consumes it only after
 * the commit (ADR-007, ADR-008), so a change that is rolled back never reaches the search.
 */
public interface ProfileEvents {

    void publish(PublicProfileChanged changed);
}
