package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.AmountResponse;
import com.carsharing.payments.application.dto.TripAuthorizationRequest;
import com.carsharing.payments.application.dto.TripAuthorizationResponse;
import com.carsharing.payments.application.dto.TripPaymentResponse;
import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.domain.model.ListingId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class, imports = {TripPaymentStatus.class, TripPaymentResponse.class})
public interface TripPaymentDtoMapper {

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "bookingId", source = "bookingId.value")
    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "refunded", expression = "java(nothingRefunded(payment.getAmount().currency()))")
    @Mapping(target = "card", expression = "java(new TripPaymentResponse.CardLabel(payment.getCardBrand(), payment.getCardLast4()))")
    @Mapping(target = "createdAt", source = "startedAt")
    TripPaymentResponse toResponse(TripPayment payment);

    List<TripPaymentResponse> toResponses(List<TripPayment> payments);

    /** The client token is passed on only while the bank waits for the renter (3-D Secure). */
    @Mapping(target = "authorizationId", source = "payment.id.value")
    @Mapping(target = "status", source = "payment.status")
    @Mapping(target = "clientToken",
            expression = "java(payment.getStatus() == TripPaymentStatus.ACTION_REQUIRED ? clientToken : null)")
    @Mapping(target = "amount", source = "payment.amount")
    @Mapping(target = "failureReason", source = "payment.failureReason")
    TripAuthorizationResponse toAuthorizationResponse(TripPayment payment, String clientToken);

    default String toApiStatus(TripPaymentStatus status) {
        return status == TripPaymentStatus.AUTHORIZING ? "PENDING" : status.name();
    }

    default AmountResponse toAmountResponse(Amount amount) {
        return new AmountResponse(amount.major(), amount.currency());
    }

    /** Refunds come in slice 3; until then nothing is ever paid back. */
    default AmountResponse nothingRefunded(String currency) {
        return toAmountResponse(new Amount(0, currency));
    }

    default TripPaymentId toTripPaymentId(UUID id) {
        return new TripPaymentId(id);
    }

    default BookingId toBookingId(UUID id) {
        return new BookingId(id);
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default DateRange toPeriod(TripAuthorizationRequest request) {
        return new DateRange(request.startDate(), request.endDate());
    }
}
