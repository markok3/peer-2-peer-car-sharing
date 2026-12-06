package com.carsharing.listing.application.service;

import com.carsharing.listing.application.dto.ChangePriceRequest;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.ReviseListingRequest;
import java.util.List;
import java.util.UUID;

/**
 * Use cases of the Listing module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates. Orchestrates; the rules live in {@code Listing}.
 */
public interface IListingService {

    ListingResponse createDraft(UUID actor, CreateListingRequest request);

    ListingResponse reviseDetails(UUID actor, UUID listingId, ReviseListingRequest request);

    ListingResponse changeDailyPrice(UUID actor, UUID listingId, ChangePriceRequest request);

    ListingResponse publish(UUID actor, UUID listingId);

    ListingResponse delist(UUID actor, UUID listingId);

    ListingResponse getListing(UUID listingId);

    List<ListingResponse> listingsOf(UUID hostId);

    List<ListingSearchResultResponse> search(ListingSearchRequest request);
}
