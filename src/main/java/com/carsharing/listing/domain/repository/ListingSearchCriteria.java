package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.enums.BodyType;
import com.carsharing.listing.domain.enums.FuelType;
import com.carsharing.listing.domain.enums.Transmission;
import com.carsharing.listing.domain.model.SearchArea;
import java.math.BigDecimal;
import java.util.List;

/**
 * Filters for searching active listings. A {@code null} filter is ignored. Either a bounding box (cars located in
 * it) or airports (cars the host hands over at any of them).
 */
public record ListingSearchCriteria(
        Double minLatitude,
        Double maxLatitude,
        Double minLongitude,
        Double maxLongitude,
        List<Airport> deliversToAnyOf,
        BodyType bodyType,
        Transmission transmission,
        FuelType fuelType,
        Integer minSeats,
        BigDecimal maxDailyPrice
) {

    /**
     * The bounding box of the search area, with the optional filters.
     */
    public static ListingSearchCriteria within(SearchArea area, BodyType bodyType, Transmission transmission,
                                               FuelType fuelType, Integer minSeats, BigDecimal maxDailyPrice) {
        return new ListingSearchCriteria(area.minLatitude(), area.maxLatitude(), area.minLongitude(),
                area.maxLongitude(), List.of(), bodyType, transmission, fuelType, minSeats, maxDailyPrice);
    }

    /** The same filters, for cars handed over at any of these airports, wherever the cars are. */
    public ListingSearchCriteria deliveringToAnyOf(List<Airport> airports) {
        return new ListingSearchCriteria(null, null, null, null, List.copyOf(airports), bodyType, transmission,
                fuelType, minSeats, maxDailyPrice);
    }
}
