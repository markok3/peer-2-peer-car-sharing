package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.RenterId;
import java.time.LocalDate;

/**
 * Keeps Booking's view of renters in step with the Renters module. Idempotent.
 */
public interface IRenterService {

    void licenseVerified(RenterId renterId, LocalDate validUntil);

    void licenseSubmitted(RenterId renterId);

    void deactivated(RenterId renterId);
}
