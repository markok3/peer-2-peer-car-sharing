package com.carsharing.booking.infrastructure.persistence.mapper;

import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.Reservation;
import com.carsharing.booking.infrastructure.persistence.entity.CarCalendarJpaEntity;
import com.carsharing.booking.infrastructure.persistence.entity.ReservationJpaEntity;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface CarCalendarPersistenceMapper {

    /**
     * Reservations are merged by the repository adapter, so they are never replaced wholesale here.
     */
    @Mapping(target = "dailyPriceAmount", source = "dailyPrice.amount")
    @Mapping(target = "dailyPriceCurrency", source = "dailyPrice.currency")
    @Mapping(target = "reservations", ignore = true)
    void updateEntity(CarCalendar calendar, @MappingTarget CarCalendarJpaEntity entity);

    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "calendar", ignore = true)
    ReservationJpaEntity toReservationEntity(Reservation reservation);

    @Mapping(target = "bookingId", ignore = true)
    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "calendar", ignore = true)
    void updateReservation(Reservation reservation, @MappingTarget ReservationJpaEntity entity);

    default CarCalendar toDomain(CarCalendarJpaEntity entity) {
        return CarCalendar.rehydrate(new ListingId(entity.getListingId()), new HostId(entity.getHostId()),
                Money.of(entity.getDailyPriceAmount(), entity.getDailyPriceCurrency()), entity.isBookable(),
                toReservations(entity.getReservations()));
    }

    List<Reservation> toReservations(List<ReservationJpaEntity> entities);

    default Reservation toReservation(ReservationJpaEntity entity) {
        return new Reservation(new BookingId(entity.getBookingId()),
                DateRange.of(entity.getStartDate(), entity.getEndDate()), entity.isActive());
    }

    default UUID toUuid(ListingId id) {
        return id.value();
    }

    default UUID toUuid(HostId id) {
        return id.value();
    }

    default UUID toUuid(BookingId id) {
        return id.value();
    }
}
