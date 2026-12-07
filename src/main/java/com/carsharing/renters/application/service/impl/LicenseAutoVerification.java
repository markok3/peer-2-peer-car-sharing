package com.carsharing.renters.application.service.impl;

import com.carsharing.renters.application.config.RentersProperties;
import com.carsharing.renters.domain.enums.LicenseCheckOutcome;
import com.carsharing.renters.domain.model.LicenseCheckResult;
import com.carsharing.renters.domain.model.RenterAccount;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Local development only ({@code app.renters.license-verification.auto-verify=true}, env
 * {@code LICENSE_AUTO_VERIFY}): stands in for the ID verification provider and approves the renter's license at
 * once, through the same aggregate methods a real decision uses ({@link RenterAccount#startLicenseCheck},
 * {@link RenterAccount#licenseCheckDecided}), so {@code DriverLicenseVerified} is published and Booking lets the
 * renter book. Does nothing when the flag is off or the license is already verified.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class LicenseAutoVerification {

    private final RentersProperties properties;
    private final Clock clock;

    boolean enabled() {
        return properties.licenseVerification().autoVerify();
    }

    /** Approves the renter's license if auto-verification is on and it isn't verified yet. The caller saves. */
    void approveIfEnabled(RenterAccount renter) {
        LocalDate today = LocalDate.now(clock);
        if (!enabled() || renter.hasValidLicenseFor(today)) {
            return;
        }
        Instant now = clock.instant();
        String checkId = "auto-" + UUID.randomUUID();
        renter.startLicenseCheck(checkId, now, today);
        renter.licenseCheckDecided(new LicenseCheckResult(renter.getId(), checkId, LicenseCheckOutcome.APPROVED, true,
                "AUTO" + checkId.substring(checkId.length() - 6).toUpperCase(), today.minusYears(5),
                today.plusYears(5), null), today, now);
        log.info("Driver's license of renter {} auto-verified (app.renters.license-verification.auto-verify)",
                renter.getId());
    }
}
