package com.carsharing.favourites.application.service.impl;

import com.carsharing.favourites.application.service.ICarService;
import com.carsharing.favourites.domain.model.Car;
import com.carsharing.favourites.domain.model.CarDetails;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.favourites.domain.repository.CarRepository;
import com.carsharing.shared.domain.Money;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Copies Listing's facts into Favourites' {@link Car} copies (see {@link ICarService}).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CarServiceImpl implements ICarService {

    private final CarRepository cars;

    @Override
    public void carListed(ListingId listingId, CarDetails details, Money dailyPrice) {
        Car car = cars.findById(listingId)
                .map(existing -> {
                    existing.relist(details, dailyPrice);
                    return existing;
                })
                .orElseGet(() -> Car.listed(listingId, details, dailyPrice));
        cars.save(car);
    }

    @Override
    public void detailsChanged(ListingId listingId, CarDetails details) {
        update(listingId, car -> car.describe(details));
    }

    @Override
    public void priceChanged(ListingId listingId, Money dailyPrice) {
        update(listingId, car -> car.reprice(dailyPrice));
    }

    @Override
    public void carPaused(ListingId listingId) {
        update(listingId, Car::pause);
    }

    @Override
    public void carDelisted(ListingId listingId) {
        update(listingId, Car::delist);
    }

    private void update(ListingId listingId, Consumer<Car> change) {
        cars.findById(listingId).ifPresent(car -> {
            change.accept(car);
            cars.save(car);
        });
    }
}
