package com.carsharing.renters.application.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.renters.*} (see application.yml).
 */
@ConfigurationProperties("app.renters")
public record RentersProperties(@DefaultValue LicenseVerification licenseVerification) {

    /**
     * The automatic driver's license check.
     *
     * @param provider    {@code fake} (local development: a page with Approve / Ask to retry) or {@code veriff}
     * @param appUrl      the web app's URL; renters only ever return to pages under it
     * @param apiUrl      this API's public URL (the fake provider's page is served from it)
     * @param veriff      Veriff's API (only for {@code provider = veriff})
     * @param autoVerify  local development only: every renter's license counts as verified at once (on the first
     *                    login, and whenever a check is started), without any provider. Never in production.
     */
    public record LicenseVerification(
            @DefaultValue("fake") String provider,
            @DefaultValue("false") boolean autoVerify,
            @DefaultValue("http://localhost:3000") String appUrl,
            @DefaultValue("http://localhost:8080") String apiUrl,
            @DefaultValue Veriff veriff
    ) {
    }

    /**
     * @param baseUrl      Veriff's API host (stationapi), from the Veriff customer portal
     * @param apiKey       the integration's API key ({@code X-AUTH-CLIENT})
     * @param sharedSecret the integration's shared secret, for the webhooks' HMAC signature
     */
    public record Veriff(
            @DefaultValue("https://stationapi.veriff.com") String baseUrl,
            @DefaultValue("") String apiKey,
            @DefaultValue("") String sharedSecret
    ) {
    }
}
