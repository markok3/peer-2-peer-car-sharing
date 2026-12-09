package com.carsharing.renters.api.controller;

import com.carsharing.renters.application.config.RentersProperties;
import com.carsharing.renters.application.service.ILicenseCheckService;
import com.carsharing.renters.domain.enums.LicenseCheckOutcome;
import com.carsharing.renters.domain.model.LicenseCheckResult;
import com.carsharing.renters.domain.model.RenterId;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/**
 * Local development only ({@code app.renters.license-verification.provider=fake}): stands in for the ID verification
 * provider's capture flow. The page offers "Approve" (a driver's license valid for five more years) and "Ask to
 * retry"; either decision is applied like a real one, then the renter goes back to the app. Never enabled with a
 * real provider.
 */
@RestController
@RequestMapping("/api/v1/dev/fake-license-checks")
@ConditionalOnProperty(name = "app.renters.license-verification.provider", havingValue = "fake", matchIfMissing = true)
@RequiredArgsConstructor
public class FakeLicenseProviderController {

    private final ILicenseCheckService licenseCheckService;
    private final RentersProperties properties;
    private final Clock clock;

    @GetMapping(value = "/{checkId}", produces = MediaType.TEXT_HTML_VALUE)
    public String page(@PathVariable String checkId, @RequestParam UUID renterId, @RequestParam String returnUrl) {
        String action = "/api/v1/dev/fake-license-checks/" + HtmlUtils.htmlEscape(checkId) + "/decision";
        String hidden = "<input type=\"hidden\" name=\"renterId\" value=\"%s\"><input type=\"hidden\" name=\"returnUrl\" value=\"%s\">"
                .formatted(renterId, HtmlUtils.htmlEscape(returnUrl));
        return """
                <!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><title>Fake ID check</title>
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <style>body{font-family:system-ui,sans-serif;max-width:28rem;margin:4rem auto;padding:0 1rem;color:#0f172a}
                button{font:inherit;padding:.75rem 1rem;border-radius:.6rem;border:1px solid #cbd5e1;margin:.25rem 0;width:100%%;cursor:pointer}
                .primary{background:#b52f87;color:#fff;border-color:#b52f87}</style></head><body>
                <h1>Fake ID check</h1>
                <p>Local development stands in for the ID verification provider. Pick what the provider decides.</p>
                <form method="post" action="%1$s">%2$s<input type="hidden" name="outcome" value="APPROVED">
                <button class="primary" type="submit">Approve the driver's license</button></form>
                <form method="post" action="%1$s">%2$s<input type="hidden" name="outcome" value="RETRY">
                <button type="submit">Ask to retry (photos not clear)</button></form>
                </body></html>
                """.formatted(action, hidden);
    }

    @PostMapping("/{checkId}/decision")
    public ResponseEntity<Void> decide(@PathVariable String checkId, @RequestParam UUID renterId,
                                       @RequestParam String returnUrl, @RequestParam LicenseCheckOutcome outcome) {
        LocalDate today = LocalDate.now(clock);
        boolean approved = outcome == LicenseCheckOutcome.APPROVED;
        licenseCheckService.decided(new LicenseCheckResult(new RenterId(renterId), checkId, outcome, approved,
                approved ? "FAKE" + checkId.substring(Math.max(0, checkId.length() - 6)).toUpperCase() : null,
                approved ? today.minusYears(5) : null, approved ? today.plusYears(5) : null,
                approved ? null : "The photos were not clear enough. Please check again in good light."));
        String target = returnUrl.startsWith(properties.licenseVerification().appUrl() + "/")
                ? returnUrl : properties.licenseVerification().appUrl();
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(target)).build();
    }
}
