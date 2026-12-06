package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.ListingId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CarCalendarRepository {

    CarCalendar save(CarCalendar calendar);

    Optional<CarCalendar> findById(ListingId listingId);

    List<CarCalendar> findAllById(Collection<ListingId> listingIds);
}
