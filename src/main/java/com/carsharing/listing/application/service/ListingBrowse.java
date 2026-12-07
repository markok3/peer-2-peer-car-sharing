package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.enums.ListingOrder;
import com.carsharing.listing.domain.repository.ListingBrowseCriteria;

/**
 * What a visitor browses without a location: the filters, the order and how many listings.
 */
public record ListingBrowse(ListingBrowseCriteria criteria, ListingOrder order, int limit) {
}
