package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import java.util.Optional;

public interface RenterRepository {

    Renter save(Renter renter);

    Optional<Renter> findById(RenterId id);
}
