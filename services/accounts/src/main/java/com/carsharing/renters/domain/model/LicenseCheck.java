package com.carsharing.renters.domain.model;

import com.carsharing.renters.domain.enums.LicenseCheckStatus;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;

/**
 * The renter's latest automatic driver's license check at the ID verification provider.
 *
 * @param checkId   the provider's id of the check (its session id)
 * @param retryHint why the renter should check again, {@code null} unless {@code RETRY_NEEDED}
 * @param decidedAt when the provider decided, {@code null} while it has not
 */
@Embeddable
public record LicenseCheck(
        String checkId,
        @Enumerated(EnumType.STRING) LicenseCheckStatus status,
        String retryHint,
        Instant startedAt,
        Instant decidedAt
) {

    public LicenseCheck {
        checkId = Guard.notBlank(checkId, "checkId");
        Guard.notNull(status, "status");
        Guard.notNull(startedAt, "startedAt");
    }

    public static LicenseCheck started(String checkId, Instant now) {
        return new LicenseCheck(checkId, LicenseCheckStatus.STARTED, null, now, null);
    }

    public boolean is(String otherCheckId) {
        return checkId.equals(otherCheckId);
    }

    LicenseCheck decided(LicenseCheckStatus newStatus, String hint, Instant now) {
        return new LicenseCheck(checkId, newStatus, hint, startedAt, now);
    }
}
