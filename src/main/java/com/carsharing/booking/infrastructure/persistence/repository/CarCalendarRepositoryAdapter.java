package com.carsharing.booking.infrastructure.persistence.repository;

import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.Reservation;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import com.carsharing.booking.infrastructure.persistence.entity.CarCalendarJpaEntity;
import com.carsharing.booking.infrastructure.persistence.entity.ReservationJpaEntity;
import com.carsharing.booking.infrastructure.persistence.mapper.CarCalendarPersistenceMapper;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CarCalendarRepositoryAdapter implements CarCalendarRepository {

    private final CarCalendarJpaRepository jpaRepository;
    private final CarCalendarPersistenceMapper mapper;

    /**
     * Merges reservations by booking id, so existing rows are updated in place and none are ever deleted.
     */
    @Override
    public CarCalendar save(CarCalendar calendar) {
        CarCalendarJpaEntity entity = jpaRepository.findById(calendar.getListingId().value())
                .orElseGet(CarCalendarJpaEntity::new);
        mapper.updateEntity(calendar, entity);
        for (Reservation reservation : calendar.getReservations()) {
            UUID bookingId = reservation.bookingId().value();
            entity.getReservations().stream()
                    .filter(existing -> existing.getBookingId().equals(bookingId))
                    .findFirst()
                    .ifPresentOrElse(existing -> mapper.updateReservation(reservation, existing),
                            () -> entity.addReservation(mapper.toReservationEntity(reservation)));
        }
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<CarCalendar> findById(ListingId listingId) {
        return jpaRepository.findById(listingId.value()).map(mapper::toDomain);
    }

    @Override
    public List<CarCalendar> findAllById(Collection<ListingId> listingIds) {
        return jpaRepository.findAllById(listingIds.stream().map(ListingId::value).toList()).stream()
                .map(mapper::toDomain)
                .toList();
    }
}
