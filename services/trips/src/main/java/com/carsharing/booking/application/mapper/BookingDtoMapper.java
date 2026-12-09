package com.carsharing.booking.application.mapper;

import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.dto.MileageResponse;
import com.carsharing.booking.domain.model.MileageTerms;
import com.carsharing.booking.domain.model.MileageUsage;
import com.carsharing.booking.application.dto.DeliveryRequestDto;
import com.carsharing.booking.application.dto.DeliveryResponse;
import com.carsharing.booking.application.dto.PickupSpotResponse;
import com.carsharing.booking.domain.model.Delivery;
import com.carsharing.booking.domain.model.DeliveryPoint;
import com.carsharing.booking.application.dto.CalendarBlockResponse;
import com.carsharing.booking.application.dto.HostCalendarResponse;
import com.carsharing.booking.application.dto.HostCarResponse;
import com.carsharing.booking.domain.model.BlockId;
import com.carsharing.booking.domain.model.CalendarBlock;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.application.dto.EarlyReturnResponse;
import com.carsharing.booking.domain.model.EarlyReturn;
import com.carsharing.booking.application.dto.UnavailablePeriodResponse;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface BookingDtoMapper {

    DateRange toPeriod(CreateBookingRequest request);

    @Mapping(target = "id", source = "booking.id")
    @Mapping(target = "listingId", source = "booking.listingId")
    @Mapping(target = "renterId", source = "booking.renterId")
    @Mapping(target = "hostId", source = "booking.hostId")
    @Mapping(target = "status", source = "booking.status")
    @Mapping(target = "bookingMode", source = "booking.bookingMode")
    @Mapping(target = "placedAt", source = "booking.placedAt")
    @Mapping(target = "responseDeadline", source = "booking.responseDeadline")
    @Mapping(target = "declineReason", source = "booking.declineReason")
    @Mapping(target = "declineMessage", source = "booking.declineMessage")
    @Mapping(target = "renterFirstName", source = "booking.renterFirstName")
    @Mapping(target = "cancelledBy", source = "booking.cancelledBy")
    @Mapping(target = "cancelledAt", source = "booking.cancelledAt")
    @Mapping(target = "cancelReason", source = "booking.cancelReason")
    @Mapping(target = "cancelMessage", source = "booking.cancelMessage")
    @Mapping(target = "startDate", source = "booking.period.startDate")
    @Mapping(target = "endDate", source = "booking.period.endDate")
    @Mapping(target = "days", expression = "java(booking.getPeriod().days())")
    @Mapping(target = "totalPriceAmount", source = "booking.totalPrice.amount")
    @Mapping(target = "totalPriceCurrency", source = "booking.totalPrice.currency")
    @Mapping(target = "dailyPriceAmount", source = "booking.dailyPrice.amount")
    @Mapping(target = "carName", source = "booking.carSummary.carName")
    @Mapping(target = "thumbnailUrl", source = "booking.carSummary.thumbnailUrl")
    @Mapping(target = "city", source = "booking.carSummary.city")
    @Mapping(target = "pickupAddress", expression = "java(booking.visiblePickupAddress())")
    @Mapping(target = "pickupSpot", expression = "java(toPickupSpot(booking))")
    @Mapping(target = "tripPriceAmount", expression = "java(booking.tripPrice().amount())")
    @Mapping(target = "delivery", expression = "java(toDelivery(booking))")
    @Mapping(target = "overlapsPendingRequest", source = "overlapsPendingRequest")
    @Mapping(target = "hostFirstName", ignore = true)
    @Mapping(target = "hostPhotoUrl", ignore = true)
    @Mapping(target = "earlyReturn", expression = "java(toEarlyReturn(booking))")
    @Mapping(target = "securityDepositAmount", source = "booking.securityDeposit.amount")
    @Mapping(target = "mileage", expression = "java(toMileage(booking))")
    BookingResponse toResponse(Booking booking, boolean overlapsPendingRequest);

    @Mapping(target = "status", source = "earlyReturn.status")
    @Mapping(target = "returnDate", source = "earlyReturn.returnDate")
    @Mapping(target = "bookedReturnDate", source = "earlyReturn.bookedReturnDate")
    @Mapping(target = "unusedDays", expression = "java(earlyReturn.unusedDays())")
    @Mapping(target = "refundPerDay", source = "refundPerDay")
    @Mapping(target = "requestedAt", source = "earlyReturn.requestedAt")
    @Mapping(target = "renterMessage", source = "earlyReturn.renterMessage")
    @Mapping(target = "answeredAt", source = "earlyReturn.answeredAt")
    @Mapping(target = "hostMessage", source = "earlyReturn.hostMessage")
    @Mapping(target = "refundAmount", source = "earlyReturn.refundAmount")
    @Mapping(target = "maxRefundAmount", source = "maxRefund")
    EarlyReturnResponse toEarlyReturnResponse(EarlyReturn earlyReturn, BigDecimal refundPerDay, BigDecimal maxRefund);

    /** The host's pin and instructions, once the trip is confirmed and Booking has the pin. */
    default PickupSpotResponse toPickupSpot(Booking booking) {
        return booking.visiblePickupSpot()
                .map(spot -> new PickupSpotResponse(spot.pickupLatitude(), spot.pickupLongitude(),
                        spot.pickupInstructions()))
                .orElse(null);
    }

    /** Where the host delivers the car; the airport instructions only once the trip is confirmed. */
    default DeliveryResponse toDelivery(Booking booking) {
        Delivery delivery = booking.getDelivery();
        if (Objects.isNull(delivery)) {
            return null;
        }
        return new DeliveryResponse(delivery.isAirport() ? "AIRPORT" : "ADDRESS", delivery.airportCode(),
                delivery.address(), delivery.latitude(), delivery.longitude(), delivery.distanceKm(),
                delivery.fee().amount(), delivery.handover(),
                booking.visiblePickupInstructions() ? delivery.instructions() : null);
    }

    default DeliveryPoint toDeliveryPoint(DeliveryRequestDto dto) {
        return Objects.isNull(dto) ? null
                : new DeliveryPoint(dto.airport(), dto.address(), dto.latitude(), dto.longitude());
    }

    /** Extra mileage v1: the allowance the renter booked with and, once the trip ended, how far it went. */
    default MileageResponse toMileage(Booking booking) {
        MileageTerms terms = booking.getMileageTerms();
        MileageUsage usage = booking.getMileageUsage();
        if (Objects.isNull(terms) && Objects.isNull(usage)) {
            return null;
        }
        return new MileageResponse(
                Objects.isNull(terms) ? null : terms.dailyLimitKm(),
                Objects.nonNull(usage) ? usage.includedKm() : booking.includedKm(),
                Objects.isNull(terms) ? null : terms.extraKmFee().amount(),
                Objects.isNull(usage) ? null : usage.pickUpOdometerKm(),
                Objects.isNull(usage) ? null : usage.returnOdometerKm(),
                Objects.isNull(usage) ? null : usage.drivenKm(),
                Objects.isNull(usage) ? null : usage.extraKm(),
                Objects.isNull(usage) || Objects.isNull(usage.extraCharge()) ? null : usage.extraCharge().amount());
    }

    /** The booking's early return, with the most the host may give back while it is open. */
    default EarlyReturnResponse toEarlyReturn(Booking booking) {
        EarlyReturn earlyReturn = booking.getEarlyReturn();
        if (Objects.isNull(earlyReturn)) {
            return null;
        }
        return toEarlyReturnResponse(earlyReturn, booking.pricePerChargedDay().amount(),
                earlyReturn.isOpen() ? booking.refundableForEarlyReturn().amount() : null);
    }

    default BookingResponse toResponse(Booking booking) {
        return toResponse(booking, false);
    }

    default List<BookingResponse> toResponses(List<Booking> bookings) {
        return bookings.stream().map(this::toResponse).toList();
    }

    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    CalendarBlockResponse toBlockResponse(CalendarBlock block);

    List<CalendarBlockResponse> toBlockResponses(List<CalendarBlock> blocks);

    @Mapping(target = "listingId", source = "calendar.listingId")
    @Mapping(target = "carName", source = "calendar.carSummary.carName")
    @Mapping(target = "thumbnailUrl", source = "calendar.carSummary.thumbnailUrl")
    @Mapping(target = "dailyPriceAmount", source = "calendar.dailyPrice.amount")
    @Mapping(target = "dailyPriceCurrency", source = "calendar.dailyPrice.currency")
    @Mapping(target = "bookingMode", source = "calendar.terms.bookingMode")
    @Mapping(target = "bookable", source = "calendar.bookable")
    // The window's active blocks, never calendar.blocks (which keeps unblocked ones as history).
    @Mapping(target = "blocks", source = "blocks")
    HostCalendarResponse toHostCalendar(CarCalendar calendar, List<BookingResponse> bookings,
                                        List<BookingResponse> requests, List<CalendarBlockResponse> blocks);

    @Mapping(target = "listingId", source = "listingId")
    @Mapping(target = "carName", source = "carSummary.carName")
    @Mapping(target = "thumbnailUrl", source = "carSummary.thumbnailUrl")
    @Mapping(target = "dailyPriceAmount", source = "dailyPrice.amount")
    @Mapping(target = "dailyPriceCurrency", source = "dailyPrice.currency")
    @Mapping(target = "bookingMode", source = "terms.bookingMode")
    HostCarResponse toHostCar(CarCalendar calendar);

    default UUID toUuid(BlockId id) {
        return id.value();
    }

    UnavailablePeriodResponse toUnavailablePeriod(DateRange period);

    List<UnavailablePeriodResponse> toUnavailablePeriods(List<DateRange> periods);

    default UUID toUuid(BookingId id) {
        return id.value();
    }

    default UUID toUuid(ListingId id) {
        return id.value();
    }

    default UUID toUuid(RenterId id) {
        return id.value();
    }

    default UUID toUuid(HostId id) {
        return id.value();
    }

    default BookingId toBookingId(UUID id) {
        return new BookingId(id);
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }
}
