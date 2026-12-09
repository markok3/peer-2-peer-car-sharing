package com.carsharing.notifications.infrastructure.provider;

import com.carsharing.notifications.application.provider.IEmailProvider;
import com.carsharing.notifications.application.provider.OutgoingEmail;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development (the default, {@code app.notifications.email.provider=log}): writes each email to the log
 * instead of sending it, so no credentials are needed.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.email.provider", havingValue = "log", matchIfMissing = true)
public class LoggingEmailProvider implements IEmailProvider {

    @Override
    public Optional<String> send(OutgoingEmail email) {
        String id = "log-" + UUID.randomUUID();
        log.info("Email (not sent, provider=log) {}\nTo: {}\nSubject: {}\n\n{}", id, email.to(), email.subject(),
                email.text());
        return Optional.of(id);
    }
}
