package com.carsharing.messaging.infrastructure.config;

import com.carsharing.messaging.application.config.MessagingProperties;
import com.carsharing.messaging.application.port.IRealtimePublisher;
import com.carsharing.messaging.infrastructure.realtime.StompTicketChannelInterceptor;
import com.carsharing.shared.infrastructure.security.SecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over a plain WebSocket at {@code /ws} (no SockJS: every supported browser has WebSocket), for Messaging's
 * real-time pushes. The in-memory simple broker serves only user queues ({@code /user/queue/messaging}); STOMP
 * heartbeats every 10 s drop dead connections (and so presence). Browsers authenticate the CONNECT frame with a
 * ticket ({@link StompTicketChannelInterceptor}); the handshake itself is open (Spring Security {@code permitAll})
 * but only from the frontend's origins. To scale out, swap the simple broker for a broker relay (RabbitMQ).
 */
@Configuration
@EnableWebSocketMessageBroker
@EnableConfigurationProperties(MessagingProperties.class)
@RequiredArgsConstructor
public class MessagingWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final long HEARTBEAT_MS = 10_000;

    private final StompTicketChannelInterceptor ticketInterceptor;
    private final SecurityProperties securityProperties;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(securityProperties.corsAllowedOrigins().toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        ThreadPoolTaskScheduler heartbeats = new ThreadPoolTaskScheduler();
        heartbeats.setPoolSize(1);
        heartbeats.setThreadNamePrefix("ws-heartbeat-");
        heartbeats.initialize();
        registry.enableSimpleBroker(IRealtimePublisher.QUEUE)
                .setHeartbeatValue(new long[]{HEARTBEAT_MS, HEARTBEAT_MS})
                .setTaskScheduler(heartbeats);
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(ticketInterceptor);
    }
}
