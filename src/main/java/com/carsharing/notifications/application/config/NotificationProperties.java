package com.carsharing.notifications.application.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.notifications.*}, set through environment variables (see application.yml).
 *
 * @param appUrl            the frontend's address, available to every template as {@code {appUrl}}
 * @param zone              times in messages (a request's deadline) are written in this zone
 * @param email             the email provider
 * @param sms               the text message (SMS) provider
 * @param phoneVerification the phone verification provider
 * @param twilio            the Twilio account, for the {@code twilio} SMS and phone verification providers
 * @param supportAlertsTo   the support team's inbox for urgent new cases; empty: no alert emails
 * @param staffAppUrl       the staff console's address (a separate frontend), for links in alerts to staff
 */
@ConfigurationProperties("app.notifications")
public record NotificationProperties(
        @DefaultValue("http://localhost:3000") String appUrl,
        @DefaultValue("Europe/Skopje") ZoneId zone,
        @DefaultValue EmailProvider email,
        @DefaultValue SmsProvider sms,
        @DefaultValue PhoneVerificationProvider phoneVerification,
        @DefaultValue Twilio twilio,
        String supportAlertsTo,
        @DefaultValue("http://localhost:3001") String staffAppUrl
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
     * @param provider            {@code log} (default: the text is only written to the log) or {@code twilio}
     *                            (Twilio Programmable Messaging)
     * @param from                who the text is from (provider {@code twilio}): an alphanumeric sender ID of up to
     *                            11 characters (letters, digits, spaces; at least one letter), for example
     *                            {@code CarSharing}, or a Twilio number in international format. Ignored when
     *                            {@code messagingServiceSid} is set
     * @param messagingServiceSid a Twilio Messaging Service ({@code MG...}) that picks the sender; optional
     */
    public record SmsProvider(
            @DefaultValue("log") String provider,
            String from,
            String messagingServiceSid
    ) {
    }

    /**
     * @param provider  {@code fake} (default: the code is written to the log and kept in memory) or {@code twilio}
     *                  (Twilio Verify, which creates, sends, stores and checks the code)
     * @param fixedCode provider {@code fake} only: every code is this value instead of a random one (local
     *                  development and scripts/seed-demo.sh); empty = random codes
     * @param locale    provider {@code twilio}: the language of the text with the code ({@code en}, {@code mk}, ...)
     */
    public record PhoneVerificationProvider(
            @DefaultValue("fake") String provider,
            String fixedCode,
            @DefaultValue("en") String locale
    ) {
    }

    /**
     * Credentials of the Twilio account; secrets only from the environment (locally {@code .env.local}).
     *
     * @param accountSid       the account's SID ({@code AC...})
     * @param authToken        the account's auth token
     * @param verifyServiceSid the Verify service that sends the phone codes ({@code VA...})
     * @param timeoutSeconds   connect and read timeout of calls to Twilio
     * @param apiUrl           Twilio's REST API (Messaging); only changed to point at a local stand-in
     * @param verifyUrl        Twilio Verify's API; only changed to point at a local stand-in
     */
    public record Twilio(
            String accountSid,
            String authToken,
            String verifyServiceSid,
            @DefaultValue("10") int timeoutSeconds,
            @DefaultValue("https://api.twilio.com") String apiUrl,
            @DefaultValue("https://verify.twilio.com") String verifyUrl
    ) {
    }
}
