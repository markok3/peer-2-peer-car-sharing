package com.carsharing.listing.application.dto;

/**
 * A listing for staff (support v6): everything the host sees (exact location included) and, while it is removed, who
 * removed it and why.
 */
public record StaffListingResponse(ListingResponse listing, StaffListingRemovalResponse removal) {
}
