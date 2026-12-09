package com.carsharing.shared.infrastructure.observability;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Sends the application's log records to the OpenTelemetry collector next to its traces (migration step 2, D16), so
 * Grafana shows a request's logs under its trace. The appender itself is declared in {@code logback-spring.xml}; it
 * needs the SDK Spring Boot builds, which exists only once the application is ready.
 */
@Configuration
public class OpenTelemetryLoggingConfig {

    @Bean
    ApplicationListener<ApplicationReadyEvent> openTelemetryAppenderInstaller(OpenTelemetry openTelemetry) {
        return event -> OpenTelemetryAppender.install(openTelemetry);
    }
}
