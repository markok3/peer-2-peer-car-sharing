package com.carsharing.support.application.service;

import com.carsharing.support.domain.enums.ClaimCaseStage;
import java.util.UUID;

/**
 * The staff-only case that follows each damage claim (claims v2), kept in step from Claims' and Payments' events
 * (used by listeners only). Idempotent by the event's id.
 */
public interface IClaimCaseService {

    /** A claim was filed: its case opens, on hold while the renter may answer. */
    void claimFiled(UUID eventId, UUID claimId, UUID hostId, String hostName, UUID bookingId, String subject,
                    String description);

    /**
     * The claim moved on: a line for staff and the case follows the claim. A claim filed before its case existed
     * (or whose filing hasn't arrived yet) gets its case now.
     */
    void claimProgressed(UUID eventId, UUID claimId, UUID hostId, UUID bookingId, String subject, String line,
                         ClaimCaseStage stage);
}
