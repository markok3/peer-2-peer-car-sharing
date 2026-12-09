package com.carsharing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * The catalog service (migration step 9): the {@code listing}, {@code favourites} and {@code vehiclecatalog}
 * modules and the shared kernel. In
 * {@code com.carsharing} like the monolith's application class, so package names never change when code moves.
 */
@Modulithic(sharedModules = "shared")
@EnableAsync
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
@SpringBootApplication
public class CatalogServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogServiceApplication.class, args);
    }
}
