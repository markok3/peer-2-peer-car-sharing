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
 * it, optionally only those the host delivers to addresses) or airports (cars the host hands over at any of them).
 */
public record ListingSearchCriteria(
        Double minLatitude,
        Double maxLatitude,
        Double minLongitude,
        Double maxLongitude,
        List<Airport> deliversToAnyOf,
        boolean offersAddressDelivery,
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
                area.maxLongitude(), List.of(), false, bodyType, transmission, fuelType, minSeats, maxDailyPrice);
    }

    /** The same filters, for cars handed over at any of these airports, wherever the cars are. */
    public ListingSearchCriteria deliveringToAnyOf(List<Airport> airports) {
        return new ListingSearchCriteria(null, null, null, null, List.copyOf(airports), false, bodyType,
                transmission, fuelType, minSeats, maxDailyPrice);
    }

    /**
     * The same filters, for cars in this (wider) area whose host delivers to addresses: the cars that may bring
     * themselves to the searched point from outside the search area.
     */
    public ListingSearchCriteria deliveringAddressesWithin(SearchArea reach) {
        return new ListingSearchCriteria(reach.minLatitude(), reach.maxLatitude(), reach.minLongitude(),
                reach.maxLongitude(), List.of(), true, bodyType, transmission, fuelType, minSeats, maxDailyPrice);
    }
}
