package com.carsharing.renters.application.port;

import com.carsharing.renters.domain.model.LicenseCheckResult;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.shared.domain.PersonName;
import java.util.Map;
import java.util.Optional;

/**
 * The ID verification provider that checks renters' driver's licenses (document + selfie). Its decision is final:
 * nobody at the company checks licenses by hand. Adapters: {@code FakeLicenseVerificationProvider} (local
 * development, approves on a button press) and {@code VeriffLicenseVerificationProvider}; chosen by
 * {@code app.renters.license-verification.provider}.
 */
public interface ILicenseVerificationProvider {

    /**
     * Opens a check for the renter.
     *
     * @param returnUrl where the provider sends the renter back when they are done
     */
    LicenseCheckSession startCheck(RenterId renterId, PersonName name, String returnUrl);

    /**
     * Reads a decision the provider sent to the webhook. Empty when the request does not come from the provider (bad
     * signature) or is not a decision.
     *
     * @param headers the request headers, names in lower case
     */
    Optional<LicenseCheckResult> readDecision(Map<String, String> headers, String body);
}
