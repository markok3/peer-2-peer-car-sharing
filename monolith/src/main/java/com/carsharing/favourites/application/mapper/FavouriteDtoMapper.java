package com.carsharing.favourites.application.mapper;

import com.carsharing.favourites.application.dto.FavouriteResponse;
import com.carsharing.favourites.domain.model.Car;
import com.carsharing.favourites.domain.model.Favourite;
import com.carsharing.favourites.domain.model.ListingId;
import com.carsharing.favourites.domain.model.RenterId;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface FavouriteDtoMapper {

    @Mapping(target = "listingId", source = "favourite.listingId.value")
    @Mapping(target = "carName", source = "car.details.carName")
    @Mapping(target = "thumbnailUrl", source = "car.details.thumbnailUrl")
    @Mapping(target = "city", source = "car.details.city")
    @Mapping(target = "dailyPriceAmount", source = "car.dailyPrice.amount")
    @Mapping(target = "dailyPriceCurrency", source = "car.dailyPrice.currency")
    @Mapping(target = "carStatus", source = "car.status")
    @Mapping(target = "savedAt", source = "favourite.savedAt")
    FavouriteResponse toResponse(Favourite favourite, Car car);

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }
}
