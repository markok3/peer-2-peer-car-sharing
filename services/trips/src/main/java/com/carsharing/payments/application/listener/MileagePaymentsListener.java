package com.carsharing.payments.application.listener;

import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.payments.application.service.IMileageChargeService;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Extra mileage v1: a trip that ended over its kilometre allowance is charged for the extra kilometres Booking worked
 * out. A provider error is rethrown, so the event publication registry delivers it again; opening is idempotent and a
 * second delivery finishes an automatic charge the provider never answered.
 */
@Component("paymentsMileageListener")
@RequiredArgsConstructor
public class MileagePaymentsListener {

    private final IMileageChargeService mileageCharges;

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        if (Objects.nonNull(event.mileage()) && event.mileage().extraKm() > 0) {
            mileageCharges.tripEnded(event.bookingId(), event.renterId(), event.hostId(), event.carName(),
                    event.mileage());
        }
    }
}
