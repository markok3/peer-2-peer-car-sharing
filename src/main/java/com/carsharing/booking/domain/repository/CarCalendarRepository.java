package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.ListingId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of the {@link CarCalendar} aggregate. Saving a calendar also saves its reservations.
 */
public interface CarCalendarRepository extends Repository<CarCalendar, ListingId> {

    CarCalendar save(CarCalendar calendar);

    Optional<CarCalendar> findById(ListingId listingId);

    List<CarCalendar> findAllById(Iterable<ListingId> listingIds);

    /** A host's cars, for the host's calendar. */
    List<CarCalendar> findByHostId(HostId hostId);
}
