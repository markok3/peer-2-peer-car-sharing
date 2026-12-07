package com.carsharing.notifications.application.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.notifications.*}, set through environment variables (see application.yml).
 *
 * @param appUrl            the frontend's address, available to every template as {@code {appUrl}}
 * @param email             the email provider
 * @param phoneVerification the phone verification provider
 */
@ConfigurationProperties("app.notifications")
public record NotificationProperties(
        @DefaultValue("http://localhost:3000") String appUrl,
        @DefaultValue("Europe/Skopje") java.time.ZoneId zone,
        @DefaultValue EmailProvider email,
        @DefaultValue PhoneVerificationProvider phoneVerification
) {

    /**
     * @param provider       {@code log} (default: only writes the email to the log), {@code smtp} (any SMTP server,
     *                       configured with {@code spring.mail.*}) or {@code sendgrid} (Twilio SendGrid's HTTP API)
     * @param fromAddress    sender address; with SendGrid it must belong to a verified sender or domain
     * @param fromName       sender name shown in the inbox
     * @param sendgridApiKey SendGrid API key with the "Mail Send" permission (provider {@code sendgrid} only)
     */
    public record EmailProvider(
            @DefaultValue("log") String provider,
            @DefaultValue("no-reply@carsharing.local") String fromAddress,
            @DefaultValue("Car Sharing") String fromName,
            String sendgridApiKey
    ) {
    }

    /**
     * @param provider {@code log} (default: the code is written to the log); a real provider is added later
     */
    public record PhoneVerificationProvider(@DefaultValue("log") String provider) {
    }
}
