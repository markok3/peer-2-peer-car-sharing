package com.carsharing.favourites.domain.repository;

import com.carsharing.favourites.domain.model.Car;
import com.carsharing.favourites.domain.model.ListingId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Favourites' local copies of listed cars. Never deleted. */
public interface CarRepository extends Repository<Car, ListingId> {

    Car save(Car car);

    Optional<Car> findById(ListingId listingId);

    List<Car> findAllById(Iterable<ListingId> listingIds);
}
