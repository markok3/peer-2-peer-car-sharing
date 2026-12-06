package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of Booking's {@link Renter} aggregate.
 */
@org.jmolecules.ddd.annotation.Repository
public interface RenterRepository extends Repository<Renter, RenterId> {

    Renter save(Renter renter);

    Optional<Renter> findById(RenterId id);
}
