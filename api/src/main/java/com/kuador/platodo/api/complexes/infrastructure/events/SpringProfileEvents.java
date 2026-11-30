package com.kuador.platodo.api.complexes.infrastructure.events;

import org.springframework.context.ApplicationEventPublisher;

import com.kuador.platodo.api.complexes.application.port.out.ProfileEvents;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;

/**
 * Publishes {@link PublicProfileChanged} as a Spring application event (ADR-007), on the thread and inside the
 * transaction of the change; {@link CatalogSyncListener} consumes it after the commit.
 */
public final class SpringProfileEvents implements ProfileEvents {

    private final ApplicationEventPublisher publisher;

    public SpringProfileEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publish(PublicProfileChanged changed) {
        publisher.publishEvent(changed);
    }
}
