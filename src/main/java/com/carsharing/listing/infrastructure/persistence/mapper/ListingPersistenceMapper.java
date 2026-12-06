package com.carsharing.listing.infrastructure.persistence.mapper;

import com.carsharing.listing.domain.model.Car;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.model.Location;
import com.carsharing.listing.domain.model.RentalTerms;
import com.carsharing.listing.infrastructure.persistence.entity.ListingJpaEntity;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(config = SharedMappingConfig.class)
public interface ListingPersistenceMapper {

    @Mapping(target = "make", source = "car.make")
    @Mapping(target = "model", source = "car.model")
    @Mapping(target = "productionYear", source = "car.year")
    @Mapping(target = "plate", source = "car.plate")
    @Mapping(target = "vin", source = "car.vin")
    @Mapping(target = "bodyType", source = "car.bodyType")
    @Mapping(target = "transmission", source = "car.transmission")
    @Mapping(target = "fuelType", source = "car.fuelType")
    @Mapping(target = "seats", source = "car.seats")
    @Mapping(target = "doors", source = "car.doors")
    @Mapping(target = "minAge", source = "rentalTerms.minAge")
    @Mapping(target = "minLicenseYears", source = "rentalTerms.minLicenseYears")
    @Mapping(target = "dailyMileageLimit", source = "rentalTerms.dailyMileageLimit")
    @Mapping(target = "smokingAllowed", source = "rentalTerms.smokingAllowed")
    @Mapping(target = "petsAllowed", source = "rentalTerms.petsAllowed")
    @Mapping(target = "latitude", source = "location.latitude")
    @Mapping(target = "longitude", source = "location.longitude")
    @Mapping(target = "address", source = "location.address")
    @Mapping(target = "city", source = "location.city")
    @Mapping(target = "dailyPriceAmount", source = "dailyPrice.amount")
    @Mapping(target = "dailyPriceCurrency", source = "dailyPrice.currency")
    ListingJpaEntity toEntity(Listing listing);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "hostId", ignore = true)
    @Mapping(target = "make", source = "car.make")
    @Mapping(target = "model", source = "car.model")
    @Mapping(target = "productionYear", source = "car.year")
    @Mapping(target = "plate", source = "car.plate")
    @Mapping(target = "vin", source = "car.vin")
    @Mapping(target = "bodyType", source = "car.bodyType")
    @Mapping(target = "transmission", source = "car.transmission")
    @Mapping(target = "fuelType", source = "car.fuelType")
    @Mapping(target = "seats", source = "car.seats")
    @Mapping(target = "doors", source = "car.doors")
    @Mapping(target = "minAge", source = "rentalTerms.minAge")
    @Mapping(target = "minLicenseYears", source = "rentalTerms.minLicenseYears")
    @Mapping(target = "dailyMileageLimit", source = "rentalTerms.dailyMileageLimit")
    @Mapping(target = "smokingAllowed", source = "rentalTerms.smokingAllowed")
    @Mapping(target = "petsAllowed", source = "rentalTerms.petsAllowed")
    @Mapping(target = "latitude", source = "location.latitude")
    @Mapping(target = "longitude", source = "location.longitude")
    @Mapping(target = "address", source = "location.address")
    @Mapping(target = "city", source = "location.city")
    @Mapping(target = "dailyPriceAmount", source = "dailyPrice.amount")
    @Mapping(target = "dailyPriceCurrency", source = "dailyPrice.currency")
    void updateEntity(Listing listing, @MappingTarget ListingJpaEntity entity);

    @Mapping(target = "year", source = "productionYear")
    Car toCar(ListingJpaEntity entity);

    RentalTerms toRentalTerms(ListingJpaEntity entity);

    Location toLocation(ListingJpaEntity entity);

    default Money toDailyPrice(ListingJpaEntity entity) {
        return Money.of(entity.getDailyPriceAmount(), entity.getDailyPriceCurrency());
    }

    /**
     * Rebuilds the aggregate through its factory method so its invariants hold.
     */
    default Listing toDomain(ListingJpaEntity entity) {
        return Listing.rehydrate(new ListingId(entity.getId()), new HostId(entity.getHostId()), toCar(entity),
                entity.getFeatures(), toRentalTerms(entity), toLocation(entity), toDailyPrice(entity),
                entity.getPhotoUrls(), entity.getStatus());
    }

    default UUID toUuid(ListingId id) {
        return id.value();
    }

    default UUID toUuid(HostId id) {
        return id.value();
    }
}
