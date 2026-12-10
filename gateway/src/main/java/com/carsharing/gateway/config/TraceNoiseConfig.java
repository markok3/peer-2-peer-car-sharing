package com.carsharing.gateway.config;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.reactive.observation.ServerRequestObservationContext;

/**
 * Keeps traces to the work users cause (step 12 v8, like the services' {@code TraceNoiseConfig}): no traces of
 * Prometheus scraping {@code /actuator/prometheus} or the kubelet's probes, and no Spring Security filter spans
 * ({@code spring.security.*}), which only say the filters ran. A refused request still shows as its server span.
 */
@Configuration
public class TraceNoiseConfig {

    @Bean
    ObservationPredicate noActuatorOrSecurityFilterTraces() {
        return (name, context) -> {
            if (name.startsWith("spring.security.")) {
                return false;
            }
            return !(context instanceof ServerRequestObservationContext server)
                    || !server.getCarrier().getPath().value().startsWith("/actuator");
        };
    }
}
