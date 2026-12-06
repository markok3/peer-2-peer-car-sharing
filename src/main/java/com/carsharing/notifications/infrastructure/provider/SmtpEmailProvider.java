package com.carsharing.notifications.infrastructure.provider;

import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.provider.IEmailProvider;
import com.carsharing.notifications.application.provider.OutgoingEmail;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * {@code app.notifications.email.provider=smtp}: any SMTP server, configured with Spring Boot's {@code spring.mail.*}
 * ({@code SPRING_MAIL_HOST}, {@code SPRING_MAIL_PORT}, {@code SPRING_MAIL_USERNAME}, {@code SPRING_MAIL_PASSWORD}).
 * Works with SendGrid's SMTP relay ({@code smtp.sendgrid.net:587}, user {@code apikey}), which Keycloak's realm emails
 * can use as well, and with a local mail catcher such as Mailpit.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.email.provider", havingValue = "smtp")
@RequiredArgsConstructor
public class SmtpEmailProvider implements IEmailProvider {

    private final JavaMailSender mailSender;
    private final NotificationProperties properties;

    @Override
    public Optional<String> send(OutgoingEmail email) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom("%s <%s>".formatted(properties.email().fromName(), properties.email().fromAddress()));
        mail.setTo(email.to());
        mail.setSubject(email.subject());
        mail.setText(email.text());
        try {
            mailSender.send(mail);
            return Optional.empty();
        } catch (MailAuthenticationException | MailParseException ex) {
            throw NotificationDeliveryException.permanent("SMTP rejected the email: " + ex.getMessage(), ex);
        } catch (MailException ex) {
            throw NotificationDeliveryException.transientFailure("SMTP failed: " + ex.getMessage(), ex);
        }
    }
}
