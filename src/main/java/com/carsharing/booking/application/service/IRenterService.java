package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.RenterId;
import java.time.LocalDate;

/**
 * Keeps Booking's view of renters in step with the Renters module. Idempotent.
 */
public interface IRenterService {

    void licenseVerified(RenterId renterId, LocalDate validUntil);

    void deactivated(RenterId renterId);

    /** Staff reinstated the account (support v6): it may book again if its license is still valid. */
    void reactivated(RenterId renterId);
}
