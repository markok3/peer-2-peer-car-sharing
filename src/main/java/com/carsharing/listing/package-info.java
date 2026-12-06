/**
 * Listing: cars that hosts offer for rent, their details, terms, location and daily price, and search.
 * Depends on Accounts (to know who is a host). Booking depends on Listing, never the other way around:
 * date availability for search comes through the {@link com.carsharing.listing.ListingAvailability} port,
 * which the Booking module implements.
 */
@ApplicationModule(displayName = "Listing", allowedDependencies = {"shared", "accounts :: events"})
package com.carsharing.listing;

import org.springframework.modulith.ApplicationModule;
