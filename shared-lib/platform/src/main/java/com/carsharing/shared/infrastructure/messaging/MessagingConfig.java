package com.carsharing.shared.infrastructure.messaging;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * What both directions of Kafka messaging share, whether or not externalization or the inbound relay are on: the
 * modules this deployable owns and the contract names of every {@code @Externalized} event on the classpath.
 */
@Configuration
@EnableConfigurationProperties(EventsProperties.class)
public class MessagingConfig {

    @Bean
    OwnedModules ownedModules(EventsProperties properties) {
        return OwnedModules.of(properties.ownedModules());
    }

    /** The {@code @Externalized} event types and their topics, scanned once. */
    @Bean
    ExternalizedEventTypes externalizedEventTypes(BeanFactory beanFactory) {
        return ExternalizedEventTypes.scan(AutoConfigurationPackages.get(beanFactory),
                MessagingConfig.class.getClassLoader());
    }
}
