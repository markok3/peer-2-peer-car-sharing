package com.carsharing.payments.infrastructure.booking;

import com.carsharing.booking.TripDeposits;
import com.carsharing.payments.application.service.ISecurityDepositService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Payments answers Booking's port {@link TripDeposits} (security deposit v1; Booking owns the interface, so it never
 * depends on Payments). Read only, from Payments' own deposits.
 */
@Component
@RequiredArgsConstructor
public class TripDepositsForBooking implements TripDeposits {

    private final ISecurityDepositService deposits;

    @Override
    public boolean isSecured(UUID bookingId) {
        return deposits.isSecured(bookingId);
    }
}
