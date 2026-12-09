package com.carsharing.renters.application.service;

import com.carsharing.renters.application.dto.LicenseCheckStartResponse;
import com.carsharing.renters.application.dto.StartLicenseCheckRequest;
import com.carsharing.renters.domain.model.LicenseCheckResult;
import java.util.Map;
import java.util.UUID;

/**
 * The automatic driver's license check: a renter starts it, the ID verification provider decides. Nobody at the
 * company verifies licenses by hand.
 */
public interface ILicenseCheckService {

    /** Opens a check at the provider and returns where to send the renter. */
    LicenseCheckStartResponse start(UUID me, StartLicenseCheckRequest request);

    /**
     * A decision arrived at the webhook. Throws {@code ForbiddenOperationException} when it does not come from the
     * provider. Idempotent.
     *
     * @param headers request headers, names in lower case
     */
    void receiveDecision(Map<String, String> headers, String body);

    /** A decision already translated (the fake provider's page, local development only). Idempotent. */
    void decided(LicenseCheckResult result);
}
