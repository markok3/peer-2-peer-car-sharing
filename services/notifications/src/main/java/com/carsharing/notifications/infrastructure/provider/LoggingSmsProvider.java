package com.carsharing.notifications.infrastructure.provider;

import com.carsharing.notifications.application.provider.ISmsProvider;
import com.carsharing.notifications.application.provider.OutgoingSms;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development (the default, {@code app.notifications.sms.provider=log}): writes each text message to the log
 * instead of sending it, so no Twilio account is needed.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.sms.provider", havingValue = "log", matchIfMissing = true)
public class LoggingSmsProvider implements ISmsProvider {

    @Override
    public Optional<String> send(OutgoingSms sms) {
        String id = "log-" + UUID.randomUUID();
        log.info("SMS (not sent, provider=log) {}\nTo: {}\n{}", id, sms.to(), sms.text());
        return Optional.of(id);
    }
}
