package com.carsharing;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * The community service (migration step 6): the {@code messaging} and {@code reviews} modules and the shared kernel. In
 * {@code com.carsharing} like the monolith's application class, so package names never change when code moves.
 */
@Modulithic(sharedModules = "shared")
@EnableAsync
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
@SpringBootApplication
public class CommunityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CommunityServiceApplication.class, args);
    }
}
