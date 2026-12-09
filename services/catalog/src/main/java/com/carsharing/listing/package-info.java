/**
 * Listing: cars that hosts offer for rent, their details, terms, location and daily price, and search.
 * A host lists a car step by step ("List your car"): the listing is saved after every step and can be resumed;
 * it goes live (or waits for the host account's activation), can be paused and resumed, delisted and relisted.
 * Depends on Hosts (to know which hosts are active) and on Media's events (which images are ready, and whose). Booking depends on Listing, never the other way around:
 * date availability for search comes through the {@link com.carsharing.listing.ListingAvailability} port,
 * which the Booking module implements.
 */
@ApplicationModule(displayName = "Listing", allowedDependencies = {"shared", "hosts :: events", "media :: events"})
package com.carsharing.listing;

import org.springframework.modulith.ApplicationModule;
