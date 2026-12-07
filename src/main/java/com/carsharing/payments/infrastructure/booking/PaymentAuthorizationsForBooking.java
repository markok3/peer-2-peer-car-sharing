package com.carsharing.payments.infrastructure.booking;

import com.carsharing.booking.PaymentAuthorization;
import com.carsharing.booking.PaymentAuthorizations;
import com.carsharing.payments.domain.model.DeliveryPlace;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import com.carsharing.shared.domain.Money;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Payments answers Booking's port {@link PaymentAuthorizations} (Booking owns the interface, so it never depends on
 * Payments). Read only. "Authorized" means a new booking may be placed with it now
 * ({@link TripPayment#isUsableForNewBooking}).
 */
@Component
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PaymentAuthorizationsForBooking implements PaymentAuthorizations {

    private final TripPaymentRepository payments;
    private final Clock clock;

    @Override
    public Optional<PaymentAuthorization> authorizationOf(UUID authorizationId) {
        return payments.findById(new TripPaymentId(authorizationId)).map(this::toAuthorization);
    }

    private PaymentAuthorization toAuthorization(TripPayment payment) {
        return new PaymentAuthorization(payment.getId().value(), payment.getRenterId().value(),
                payment.getListingId().value(), payment.getPeriod().startDate(), payment.getPeriod().endDate(),
                Money.of(payment.getAmount().major(), payment.getAmount().currency()),
                payment.isUsableForNewBooking(clock.instant()),
                Objects.isNull(payment.getBookingId()) ? null : payment.getBookingId().value(),
                payment.deliveryPlace().map(DeliveryPlace::airportCode).orElse(null),
                payment.deliveryPlace().map(DeliveryPlace::latitude).orElse(null),
                payment.deliveryPlace().map(DeliveryPlace::longitude).orElse(null));
    }
}
