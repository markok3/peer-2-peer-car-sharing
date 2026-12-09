package com.carsharing.favourites.application.service.impl;

import com.carsharing.favourites.application.dto.FavouriteResponse;
import com.carsharing.favourites.application.mapper.FavouriteDtoMapper;
import com.carsharing.favourites.application.port.ICarDirectory;
import com.carsharing.favourites.application.service.IFavouriteService;
import com.carsharing.favourites.domain.exception.CarNotFoundException;
import com.carsharing.favourites.domain.model.Car;
import com.carsharing.favourites.domain.model.Favourite;
import com.carsharing.favourites.domain.model.FavouriteId;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.favourites.domain.model.RenterId;
import com.carsharing.favourites.domain.repository.CarRepository;
import com.carsharing.favourites.domain.repository.FavouriteRepository;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of Favourites (see {@link IFavouriteService}). Orchestrates; the rules live in {@link Favourite} and
 * {@link Car}.
 * <p>
 * Saving a car Favourites has no copy of yet (listed before Favourites existed) asks Listing once through
 * {@link ICarDirectory} and stores the copy in the same transaction as the favourite: a documented exception to one
 * aggregate per transaction, like the local image copies (the copy only repeats Listing's facts and decides nothing).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class FavouriteServiceImpl implements IFavouriteService {

    private final FavouriteRepository favourites;
    private final CarRepository cars;
    private final ICarDirectory carDirectory;
    private final FavouriteDtoMapper mapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<FavouriteResponse> favouritesOf(UUID renter) {
        List<Favourite> saved = favourites.findSavedBy(mapper.toRenterId(renter));
        Map<ListingId, Car> carsById = cars.findAllById(saved.stream().map(Favourite::getListingId).toList())
                .stream()
                .collect(Collectors.toMap(Car::getListingId, Function.identity()));
        return saved.stream()
                .filter(favourite -> carsById.containsKey(favourite.getListingId()))
                .map(favourite -> mapper.toResponse(favourite, carsById.get(favourite.getListingId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> savedListingIds(UUID renter) {
        return favourites.findSavedBy(mapper.toRenterId(renter)).stream()
                .map(favourite -> favourite.getListingId().value())
                .toList();
    }

    @Override
    public FavouriteResponse save(UUID renter, UUID listingId) {
        RenterId renterId = mapper.toRenterId(renter);
        Car car = carToSave(mapper.toListingId(listingId));
        Favourite favourite = favourites.findByRenterIdAndListingId(renterId, car.getListingId())
                .map(existing -> {
                    existing.saveAgain(car, clock.instant());
                    return existing;
                })
                .orElseGet(() -> Favourite.save(FavouriteId.newId(), renterId, car, clock.instant()));
        return mapper.toResponse(favourites.save(favourite), car);
    }

    @Override
    public void remove(UUID renter, UUID listingId) {
        favourites.findByRenterIdAndListingId(mapper.toRenterId(renter), mapper.toListingId(listingId))
                .ifPresent(favourite -> {
                    favourite.remove(clock.instant());
                    favourites.save(favourite);
                });
    }

    /** The local copy, or a new one made from Listing's answer for a car listed before Favourites existed. */
    private Car carToSave(ListingId listingId) {
        return cars.findById(listingId)
                .orElseGet(() -> carDirectory.carOf(listingId)
                        .map(Car::copyOf)
                        .map(cars::save)
                        .orElseThrow(() -> new CarNotFoundException(listingId)));
    }
}
