package com.carsharing.renters.infrastructure.verification;

import com.carsharing.renters.application.config.RentersProperties;
import com.carsharing.renters.application.port.ILicenseVerificationProvider;
import com.carsharing.renters.application.port.LicenseCheckSession;
import com.carsharing.renters.domain.model.LicenseCheckResult;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.shared.domain.PersonName;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development only: sends the renter to a page of this API ({@code FakeLicenseProviderController}) where a
 * button approves the check or asks the renter to retry, without a real provider account. Its decisions never come
 * through the webhook, so {@link #readDecision} accepts nothing.
 */
@Component
@ConditionalOnProperty(name = "app.renters.license-verification.provider", havingValue = "fake", matchIfMissing = true)
@RequiredArgsConstructor
public class FakeLicenseVerificationProvider implements ILicenseVerificationProvider {

    private final RentersProperties properties;

    @Override
    public LicenseCheckSession startCheck(RenterId renterId, PersonName name, String returnUrl) {
        String checkId = "fake-" + UUID.randomUUID();
        String url = "%s/api/v1/dev/fake-license-checks/%s?renterId=%s&returnUrl=%s".formatted(
                properties.licenseVerification().apiUrl(), checkId, renterId.value(),
                URLEncoder.encode(returnUrl, StandardCharsets.UTF_8));
        return new LicenseCheckSession(checkId, url);
    }

    @Override
    public Optional<LicenseCheckResult> readDecision(Map<String, String> headers, String body) {
        return Optional.empty();
    }
}
