package com.carsharing.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * The edge of the car sharing platform (migration step 2, docs/architecture/migration-step-2-gateway-v1.md): routes
 * each service's paths under {@code /api/v1} and {@code /ws} to it (since step 11 without a catch-all: an unknown path
 * is a 404), checks access tokens, answers CORS and turns an unreachable service into a 503. It holds no business rules.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
