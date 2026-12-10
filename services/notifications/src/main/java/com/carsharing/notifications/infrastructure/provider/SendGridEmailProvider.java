package com.carsharing.notifications.infrastructure.provider;

import com.carsharing.notifications.NotificationDeliveryException;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.provider.IEmailProvider;
import com.carsharing.notifications.application.provider.OutgoingEmail;
import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * {@code app.notifications.email.provider=sendgrid}: Twilio SendGrid's v3 Mail Send API
 * ({@code POST https://api.sendgrid.com/v3/mail/send}, bearer API key, answers 202 with {@code X-Message-Id}).
 * Needs {@code SENDGRID_API_KEY} and a {@code fromAddress} of a verified sender or domain.
 */
@Component
@ConditionalOnProperty(name = "app.notifications.email.provider", havingValue = "sendgrid")
@RequiredArgsConstructor
public class SendGridEmailProvider implements IEmailProvider {

    private final NotificationProperties properties;

    /** Spring Boot's builder, so every call is traced (observation) and carries the trace to the other side. */
    private final RestClient.Builder restClients;

    private RestClient sendGrid;

    @PostConstruct
    void checkConfiguration() {
        this.sendGrid = restClients.baseUrl("https://api.sendgrid.com").build();
        if (!StringUtils.hasText(properties.email().sendgridApiKey())) {
            throw new IllegalStateException(
                    "app.notifications.email.provider=sendgrid needs SENDGRID_API_KEY to be set");
        }
    }

    @Override
    public Optional<String> send(OutgoingEmail email) {
        Map<String, Object> body = Map.of(
                "personalizations", List.of(Map.of("to", List.of(Map.of("email", email.to())))),
                "from", Map.of("email", properties.email().fromAddress(), "name", properties.email().fromName()),
                "subject", email.subject(),
                "content", List.of(Map.of("type", "text/plain", "value", email.text())));
        try {
            ResponseEntity<Void> response = sendGrid.post()
                    .uri("/v3/mail/send")
                    .headers(headers -> headers.setBearerAuth(properties.email().sendgridApiKey()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            return Optional.ofNullable(response.getHeaders().getFirst("X-Message-Id"));
        } catch (RestClientResponseException ex) {
            boolean permanent = ex.getStatusCode().is4xxClientError()
                    && ex.getStatusCode().value() != HttpStatus.TOO_MANY_REQUESTS.value();
            throw new NotificationDeliveryException("SendGrid answered %s: %s".formatted(ex.getStatusCode().value(),
                    ex.getResponseBodyAsString()), permanent, ex);
        } catch (RestClientException ex) {
            throw NotificationDeliveryException.transientFailure("SendGrid could not be reached: " + ex.getMessage(),
                    ex);
        }
    }
}
