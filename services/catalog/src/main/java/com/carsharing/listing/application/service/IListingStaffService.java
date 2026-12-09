package com.carsharing.listing.application.service;

import com.carsharing.listing.application.dto.RemoveListingRequest;
import com.carsharing.listing.application.dto.RestoreListingRequest;
import com.carsharing.listing.application.dto.StaffListingResponse;
import com.carsharing.listing.application.dto.StaffListingSearchResponse;
import com.carsharing.listing.domain.enums.ListingStatus;
import java.util.UUID;

/** Staff work with listings (support v6): search, read any listing, remove it from the platform and restore it. */
public interface IListingStaffService {

    StaffListingSearchResponse search(String query, UUID hostId, ListingStatus status, int page, int size);

    StaffListingResponse get(UUID listingId);

    StaffListingResponse remove(UUID listingId, UUID staffId, RemoveListingRequest request);

    StaffListingResponse restore(UUID listingId, UUID staffId, RestoreListingRequest request);
}
