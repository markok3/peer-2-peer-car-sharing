package com.carsharing.support.infrastructure.config;

import com.carsharing.support.application.config.SupportProperties;
import com.carsharing.support.domain.model.SlaPolicy;
import com.carsharing.support.domain.model.SlaTargets;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Binds {@code app.support.*} and builds the SLA policy from it. */
@Configuration
@EnableConfigurationProperties(SupportProperties.class)
public class SupportConfig {

    @Bean
    SlaPolicy supportSlaPolicy(SupportProperties properties) {
        SupportProperties.Sla sla = properties.sla();
        return new SlaPolicy(new SlaTargets(sla.urgentFirstReply(), sla.urgentNextReply()),
                new SlaTargets(sla.highFirstReply(), sla.highNextReply()),
                new SlaTargets(sla.normalFirstReply(), sla.normalNextReply()),
                new SlaTargets(sla.lowFirstReply(), sla.lowNextReply()));
    }
}
