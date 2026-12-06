package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.IRenterService;
import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.RenterRepository;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps Booking's view of renters in step with the Renters module. Idempotent.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class RenterServiceImpl implements IRenterService {

    private final RenterRepository renters;

    @Override
    public void licenseVerified(RenterId renterId, LocalDate validUntil) {
        Renter renter = renters.findById(renterId)
                .map(existing -> {
                    existing.licenseVerified(validUntil);
                    return existing;
                })
                .orElseGet(() -> Renter.withVerifiedLicense(renterId, validUntil));
        renters.save(renter);
    }

    @Override
    public void licenseSubmitted(RenterId renterId) {
        renters.findById(renterId).ifPresent(renter -> {
            renter.licenseUnverified();
            renters.save(renter);
        });
    }

    @Override
    public void deactivated(RenterId renterId) {
        renters.findById(renterId).ifPresent(renter -> {
            renter.deactivate();
            renters.save(renter);
        });
    }
}
