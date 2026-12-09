package com.carsharing.shared.infrastructure.messaging;

import java.util.Map;
import org.springframework.modulith.events.EventExternalizationConfiguration;
import org.springframework.modulith.events.RoutingTarget;

/**
 * Spring Modulith's externalization configuration narrowed to the events of the modules this deployable owns. An event
 * of another module, republished in-process by the inbound relay, is not selected, so it is never sent back to Kafka.
 * Everything else (routing by {@code @Externalized}, headers, body) is the wrapped configuration's.
 */
final class OwnedEventsExternalization implements EventExternalizationConfiguration {

    private final EventExternalizationConfiguration delegate;
    private final OwnedModules ownedModules;

    OwnedEventsExternalization(EventExternalizationConfiguration delegate, OwnedModules ownedModules) {
        this.delegate = delegate;
        this.ownedModules = ownedModules;
    }

    @Override
    public boolean supports(Object event) {
        return ownedModules.owns(event.getClass()) && delegate.supports(event);
    }

    @Override
    public Object map(Object event) {
        return delegate.map(event);
    }

    @Override
    public RoutingTarget determineTarget(Object event) {
        return delegate.determineTarget(event);
    }

    @Override
    public Map<String, Object> getHeadersFor(Object event) {
        return delegate.getHeadersFor(event);
    }

    @Override
    public boolean serializeExternalization() {
        return delegate.serializeExternalization();
    }
}
