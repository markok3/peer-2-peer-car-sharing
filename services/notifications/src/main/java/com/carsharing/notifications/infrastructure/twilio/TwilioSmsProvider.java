package com.carsharing.notifications.infrastructure.twilio;

import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.provider.ISmsProvider;
import com.carsharing.notifications.application.provider.OutgoingSms;
import jakarta.annotation.PostConstruct;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * {@code app.notifications.sms.provider=twilio}: Twilio Programmable Messaging
 * ({@code POST https://api.twilio.com/2010-04-01/Accounts/{AccountSid}/Messages.json}, form-encoded {@code To},
 * {@code Body} and {@code From} or {@code MessagingServiceSid}; answers 201 with the message's {@code sid}).
 * <p>
 * Needs {@code TWILIO_ACCOUNT_SID}, {@code TWILIO_AUTH_TOKEN} and a sender: {@code TWILIO_SMS_FROM} (an alphanumeric
 * sender ID such as {@code CarSharing}, which North Macedonia accepts without registration, or a Twilio number) or
 * {@code TWILIO_MESSAGING_SERVICE_SID}. The destination country must be allowed under Messaging → Settings → Geo
 * permissions. Rejected numbers (invalid, landline, unsubscribed with STOP, not verified on a trial account) are
 * permanent failures; rate limits and outages are retried by the event publication registry.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.notifications.sms.provider", havingValue = "twilio")
@RequiredArgsConstructor
public class TwilioSmsProvider implements ISmsProvider {

    private final NotificationProperties properties;
    /** Spring Boot's builder, so every call is traced (observation) and carries the trace to the other side. */
    private final RestClient.Builder restClients;
    private RestClient twilio;

    @PostConstruct
    void connect() {
        NotificationProperties.Twilio account = properties.twilio();
        TwilioApi.requireAccount(account, "app.notifications.sms.provider=twilio");
        if (!StringUtils.hasText(properties.sms().from()) && !StringUtils.hasText(properties.sms().messagingServiceSid())) {
            throw new IllegalStateException("app.notifications.sms.provider=twilio needs a sender: TWILIO_SMS_FROM "
                    + "(for example CarSharing) or TWILIO_MESSAGING_SERVICE_SID");
        }
        this.twilio = TwilioApi.client(restClients, account.apiUrl() + "/2010-04-01/Accounts/" + account.accountSid(),
                account);
        log.info("Text messages are sent by Twilio from {}", StringUtils.hasText(properties.sms().messagingServiceSid())
                ? "messaging service " + properties.sms().messagingServiceSid() : properties.sms().from());
    }

    @Override
    public Optional<String> send(OutgoingSms sms) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", sms.to());
        form.add("Body", sms.text());
        if (StringUtils.hasText(properties.sms().messagingServiceSid())) {
            form.add("MessagingServiceSid", properties.sms().messagingServiceSid().strip());
        } else {
            form.add("From", properties.sms().from().strip());
        }
        try {
            Map<?, ?> message = twilio.post()
                    .uri("/Messages.json")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            return Optional.ofNullable(message).map(body -> body.get("sid")).map(Object::toString);
        } catch (RestClientException ex) {
            throw TwilioApi.failure("send a text message", ex);
        }
    }
}
