package com.carsharing.renters.infrastructure.verification;

import com.carsharing.renters.application.config.RentersProperties;
import com.carsharing.renters.application.port.ILicenseVerificationProvider;
import com.carsharing.renters.application.port.LicenseCheckSession;
import com.carsharing.renters.domain.enums.LicenseCheckOutcome;
import com.carsharing.renters.domain.model.LicenseCheckResult;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.shared.domain.PersonName;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Anticorruption layer to Veriff (https://devdocs.veriff.com): opens a session for a driver's license plus selfie
 * ({@code POST /v1/sessions}, the renter's id as {@code vendorData}) and translates the decision webhook, signed with
 * {@code X-HMAC-SIGNATURE} (HMAC-SHA256 of the raw body with the integration's shared secret), into Renters' terms.
 * Veriff's {@code validUntil} must be enabled for the integration by Veriff.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.renters.license-verification.provider", havingValue = "veriff")
public class VeriffLicenseVerificationProvider implements ILicenseVerificationProvider {

    private static final String HMAC = "HmacSHA256";

    private final RestClient veriff;
    private final RentersProperties.Veriff settings;
    private final JsonMapper json = JsonMapper.builder().build();

    public VeriffLicenseVerificationProvider(RentersProperties properties, RestClient.Builder restClients) {
        this.settings = properties.licenseVerification().veriff();
        SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(Duration.ofSeconds(5));
        timeouts.setReadTimeout(Duration.ofSeconds(15));
        this.veriff = restClients.baseUrl(settings.baseUrl()).requestFactory(timeouts).build();
    }

    @Override
    public LicenseCheckSession startCheck(RenterId renterId, PersonName name, String returnUrl) {
        SessionRequest request = new SessionRequest(new SessionRequest.Verification(returnUrl,
                new SessionRequest.Person(name.firstName(), name.lastName()), renterId.value().toString(),
                new SessionRequest.Document("DRIVERS_LICENSE")));
        SessionResponse response = veriff.post()
                .uri("/v1/sessions")
                .header("X-AUTH-CLIENT", settings.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(SessionResponse.class);
        if (Objects.isNull(response) || Objects.isNull(response.verification())) {
            throw new IllegalStateException("Veriff did not open a session");
        }
        return new LicenseCheckSession(response.verification().id(), response.verification().url());
    }

    @Override
    public Optional<LicenseCheckResult> readDecision(Map<String, String> headers, String body) {
        if (!signedByVeriff(headers.get("x-hmac-signature"), body)) {
            log.warn("Ignored a license check webhook with a missing or wrong signature");
            return Optional.empty();
        }
        Decision decision = json.readValue(body, Decision.class);
        Decision.Verification verification = decision.verification();
        if (Objects.isNull(verification) || Objects.isNull(verification.vendorData())) {
            return Optional.empty();
        }
        RenterId renterId = new RenterId(UUID.fromString(verification.vendorData()));
        Decision.Document document = verification.document();
        LicenseCheckOutcome outcome = switch (Objects.requireNonNullElse(verification.status(), "")) {
            case "approved" -> LicenseCheckOutcome.APPROVED;
            case "review" -> LicenseCheckOutcome.IN_REVIEW;
            default -> LicenseCheckOutcome.RETRY; // declined, resubmission_requested, expired, abandoned
        };
        return Optional.of(new LicenseCheckResult(
                renterId,
                verification.id(),
                outcome,
                Objects.nonNull(document) && "DRIVERS_LICENSE".equals(document.type()),
                Objects.isNull(document) ? null : document.number(),
                Objects.isNull(document) ? null : date(document.validFrom()),
                Objects.isNull(document) ? null : date(document.validUntil()),
                outcome == LicenseCheckOutcome.RETRY ? verification.reason() : null));
    }

    private boolean signedByVeriff(String signature, String body) {
        if (Objects.isNull(signature) || settings.sharedSecret().isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(settings.sharedSecret().getBytes(StandardCharsets.UTF_8), HMAC));
            byte[] expected = HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)))
                    .getBytes(StandardCharsets.UTF_8);
            return MessageDigest.isEqual(expected, signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Cannot check Veriff's signature", e);
        }
    }

    private static LocalDate date(String value) {
        return Objects.isNull(value) || value.isBlank() ? null : LocalDate.parse(value);
    }

    record SessionRequest(Verification verification) {
        record Verification(String callback, Person person, String vendorData, Document document) {
        }

        record Person(String firstName, String lastName) {
        }

        record Document(String type) {
        }
    }

    record SessionResponse(String status, Verification verification) {
        record Verification(String id, String url) {
        }
    }

    record Decision(String status, Verification verification) {
        record Verification(String id, String status, String reason, String vendorData, Document document) {
        }

        record Document(String type, String number, String validFrom, String validUntil) {
        }
    }
}
