package com.carsharing.messaging.application.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.messaging.*} (see application.yml).
 *
 * @param pageSize          messages per history page when the client asks for no size
 * @param maxPageSize       the most messages one page may hold
 * @param realtimeTicketTtl how long a WebSocket ticket can be used (once) after it was issued
 */
@ConfigurationProperties("app.messaging")
public record MessagingProperties(
        @DefaultValue("30") int pageSize,
        @DefaultValue("100") int maxPageSize,
        @DefaultValue("PT30S") Duration realtimeTicketTtl
) {
}
