package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.AmountResponse;
import com.carsharing.payments.application.dto.CancellationRefundResponse;
import com.carsharing.payments.application.dto.TripAuthorizationRequest;
import com.carsharing.payments.application.dto.TripAuthorizationResponse;
import com.carsharing.payments.application.dto.TripPaymentResponse;
import com.carsharing.payments.application.dto.StaffDisputeResponse;
import com.carsharing.payments.application.dto.StaffRefundResponse;
import com.carsharing.payments.application.dto.StaffTripPaymentResponse;
import com.carsharing.payments.domain.model.Dispute;
import com.carsharing.payments.domain.model.Refund;
import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.application.dto.DeliveryPlaceDto;
import com.carsharing.payments.domain.model.DeliveryPlace;
import com.carsharing.payments.domain.model.ListingId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class, imports = {Amount.class, TripPaymentStatus.class, TripPaymentResponse.class})
public interface TripPaymentDtoMapper {

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "bookingId", source = "bookingId.value")
    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "refunded",
            expression = "java(toAmountResponse(new Amount(payment.getRefundedMinor(), payment.getAmount().currency())))")
    @Mapping(target = "card", expression = "java(new TripPaymentResponse.CardLabel(payment.getCardBrand(), payment.getCardLast4()))")
    @Mapping(target = "createdAt", source = "startedAt")
    TripPaymentResponse toResponse(TripPayment payment);

    List<TripPaymentResponse> toResponses(List<TripPayment> payments);

    // --- Staff (support v6) -------------------------------------------------------------------------------------

    @Mapping(target = "id", source = "payment.id.value")
    @Mapping(target = "bookingId", source = "payment.bookingId.value")
    @Mapping(target = "renterId", source = "payment.renterId.value")
    @Mapping(target = "hostId", source = "payment.hostId.value")
    @Mapping(target = "carName", source = "payment.carName")
    @Mapping(target = "status", source = "payment.status")
    @Mapping(target = "amount", source = "payment.amount")
    @Mapping(target = "deliveryFee",
            expression = "java(toAmountResponse(new Amount(payment.getDeliveryFeeMinor(), payment.getAmount().currency())))")
    @Mapping(target = "refunded",
            expression = "java(toAmountResponse(new Amount(payment.getRefundedMinor(), payment.getAmount().currency())))")
    @Mapping(target = "refundable",
            expression = "java(toAmountResponse(new Amount(Math.max(0, payment.refundableMinor()), payment.getAmount().currency())))")
    @Mapping(target = "goodwillRefunded", source = "goodwillRefunded")
    @Mapping(target = "agentGoodwillLeft", source = "agentGoodwillLeft")
    @Mapping(target = "card", expression = "java(new TripPaymentResponse.CardLabel(payment.getCardBrand(), payment.getCardLast4()))")
    @Mapping(target = "authorizedAt", source = "payment.authorizedAt")
    @Mapping(target = "capturedAt", source = "payment.capturedAt")
    @Mapping(target = "voidedAt", source = "payment.voidedAt")
    @Mapping(target = "voidReason", source = "payment.voidReason")
    @Mapping(target = "failureReason", source = "payment.failureReason")
    @Mapping(target = "refunds", expression = "java(toStaffRefunds(payment))")
    @Mapping(target = "disputes", expression = "java(toStaffDisputes(payment))")
    StaffTripPaymentResponse toStaffResponse(TripPayment payment, Amount goodwillRefunded, Amount agentGoodwillLeft);

    default List<StaffRefundResponse> toStaffRefunds(TripPayment payment) {
        String currency = payment.getAmount().currency();
        return payment.getRefunds().stream()
                .sorted(java.util.Comparator.comparing(Refund::getRequestedAt))
                .map(refund -> new StaffRefundResponse(refund.getId().value(),
                        toAmountResponse(new Amount(refund.getAmountMinor(), currency)), refund.getReason(),
                        refund.getStatus().name(), refund.getRequestedAt(), refund.getCompletedAt(),
                        refund.getFailureReason(), refund.getRequestedBy(), refund.getNote(), refund.getCaseId()))
                .toList();
    }

    default List<StaffDisputeResponse> toStaffDisputes(TripPayment payment) {
        String currency = payment.getAmount().currency();
        return payment.getDisputes().stream()
                .sorted(java.util.Comparator.comparing(Dispute::getOpenedAt))
                .map(dispute -> new StaffDisputeResponse(dispute.getId().value(),
                        toAmountResponse(new Amount(dispute.getAmountMinor(), currency)), dispute.getReason(),
                        dispute.getStatus().name(), dispute.getOpenedAt(), dispute.getRespondBy(),
                        dispute.getClosedAt()))
                .toList();
    }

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

    default CancellationRefundResponse toCancellationRefund(TripPayment payment, long refundMinor) {
        boolean charged = payment.getStatus().wasCharged();
        return new CancellationRefundResponse(charged, toAmountResponse(payment.getAmount()),
                toAmountResponse(new Amount(refundMinor, payment.getAmount().currency())),
                charged && refundMinor == payment.getAmount().minor() - payment.getRefundedMinor());
    }

    default TripPaymentId toTripPaymentId(UUID id) {
        return new TripPaymentId(id);
    }

    default BookingId toBookingId(UUID id) {
        return new BookingId(id);
    }

    /** An airport code wins over an address; blank means none. */
    default DeliveryPlace toDeliveryPlace(DeliveryPlaceDto dto) {
        if (java.util.Objects.isNull(dto)) {
            return null;
        }
        if (java.util.Objects.nonNull(dto.airport()) && !dto.airport().isBlank()) {
            return new DeliveryPlace(dto.airport().strip(), null, null, null);
        }
        return new DeliveryPlace(null, dto.address(), dto.latitude(), dto.longitude());
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default DateRange toPeriod(TripAuthorizationRequest request) {
        return new DateRange(request.startDate(), request.endDate());
    }
}
