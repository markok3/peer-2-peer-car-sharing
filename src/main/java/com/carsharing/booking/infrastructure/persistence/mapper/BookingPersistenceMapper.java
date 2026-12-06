package com.carsharing.booking.infrastructure.persistence.mapper;

import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.infrastructure.persistence.entity.BookingJpaEntity;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface BookingPersistenceMapper {

    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "totalPriceAmount", source = "totalPrice.amount")
    @Mapping(target = "totalPriceCurrency", source = "totalPrice.currency")
    BookingJpaEntity toEntity(Booking booking);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "startDate", source = "period.startDate")
    @Mapping(target = "endDate", source = "period.endDate")
    @Mapping(target = "totalPriceAmount", source = "totalPrice.amount")
    @Mapping(target = "totalPriceCurrency", source = "totalPrice.currency")
    void updateEntity(Booking booking, @MappingTarget BookingJpaEntity entity);

    default Booking toDomain(BookingJpaEntity entity) {
        return Booking.rehydrate(new BookingId(entity.getId()), new ListingId(entity.getListingId()),
                new RenterId(entity.getRenterId()), new HostId(entity.getHostId()),
                DateRange.of(entity.getStartDate(), entity.getEndDate()),
                Money.of(entity.getTotalPriceAmount(), entity.getTotalPriceCurrency()), entity.getStatus());
    }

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
}
