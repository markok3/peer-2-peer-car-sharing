/**
 * Listing: cars that hosts offer for rent, their details, terms, location and daily price, and search.
 * Depends on Hosts (to know which hosts are active). Booking depends on Listing, never the other way around:
 * date availability for search comes through the {@link com.carsharing.listing.ListingAvailability} port,
 * which the Booking module implements.
 */
@ApplicationModule(displayName = "Listing", allowedDependencies = {"shared", "hosts :: events"})
package com.carsharing.listing;

import org.springframework.modulith.ApplicationModule;
