package com.carsharing.booking.application.mapper;

import com.carsharing.booking.application.dto.BookingResponse;
import com.carsharing.booking.application.dto.UnavailablePeriodResponse;
import com.carsharing.booking.application.dto.CreateBookingRequest;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface BookingDtoMapper {

    DateRange toPeriod(CreateBookingRequest request);

    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "days", expression = "java(booking.getPeriod().days())")
    @Mapping(target = "totalPriceAmount", source = "totalPrice.amount")
    @Mapping(target = "totalPriceCurrency", source = "totalPrice.currency")
    @Mapping(target = "dailyPriceAmount", source = "dailyPrice.amount")
    @Mapping(target = "carName", source = "carSummary.carName")
    @Mapping(target = "thumbnailUrl", source = "carSummary.thumbnailUrl")
    @Mapping(target = "city", source = "carSummary.city")
    @Mapping(target = "pickupAddress", expression = "java(booking.visiblePickupAddress())")
    @Mapping(target = "responseDeadline", ignore = true)
    @Mapping(target = "declineReason", ignore = true)
    @Mapping(target = "declineMessage", ignore = true)
    @Mapping(target = "overlapsPendingRequest", ignore = true)
    BookingResponse toResponse(Booking booking);

    UnavailablePeriodResponse toUnavailablePeriod(DateRange period);

    List<UnavailablePeriodResponse> toUnavailablePeriods(List<DateRange> periods);

    List<BookingResponse> toResponses(List<Booking> bookings);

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
