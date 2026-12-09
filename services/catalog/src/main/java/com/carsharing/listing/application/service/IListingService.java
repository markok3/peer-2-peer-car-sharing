package com.carsharing.listing.application.service;

import com.carsharing.listing.application.dto.AcknowledgeSafetyStandardsRequest;
import com.carsharing.listing.application.dto.ArrangePhotosRequest;
import com.carsharing.listing.application.dto.AirportResponse;
import com.carsharing.listing.application.dto.ChangeDeliveryRequest;
import com.carsharing.listing.application.dto.ChangePriceRequest;
import com.carsharing.listing.application.dto.ChangeMileageRequest;
import com.carsharing.listing.application.dto.ChangeSecurityDepositRequest;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.DescribeCarRequest;
import com.carsharing.listing.application.dto.DescribeVehicleRequest;
import com.carsharing.listing.application.dto.ListingBrowseRequest;
import com.carsharing.listing.application.dto.ListingCitiesRequest;
import com.carsharing.listing.application.dto.ListingCityResponse;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.PublicListingResponse;
import com.carsharing.listing.application.dto.SetAvailabilityRequest;
import com.carsharing.listing.application.dto.SetGoalsRequest;
import com.carsharing.listing.application.dto.SetMonthlyTripsRequest;
import java.util.List;
import java.util.UUID;

/**
 * Use cases of the Listing module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates. Orchestrates; the rules live in {@code Listing}.
 * The host's own use cases take the logged-in host's id ({@code actor}).
 */
public interface IListingService {

    // --- Listing a car step by step ("List your car") ---

    ListingResponse start(UUID actor);

    ListingResponse describeCar(UUID actor, UUID listingId, DescribeCarRequest request);

    ListingResponse setGoals(UUID actor, UUID listingId, SetGoalsRequest request);

    ListingResponse setMonthlyTrips(UUID actor, UUID listingId, SetMonthlyTripsRequest request);

    ListingResponse setAvailability(UUID actor, UUID listingId, SetAvailabilityRequest request);

    ListingResponse describeVehicle(UUID actor, UUID listingId, DescribeVehicleRequest request);

    ListingResponse arrangePhotos(UUID actor, UUID listingId, ArrangePhotosRequest request);

    ListingResponse acknowledgeSafetyStandards(UUID actor, UUID listingId, AcknowledgeSafetyStandardsRequest request);

    // --- Creating in one go (API clients, demo data) ---

    ListingResponse createDraft(UUID actor, CreateListingRequest request);

    ListingResponse changeDailyPrice(UUID actor, UUID listingId, ChangePriceRequest request);

    /** How the host delivers the car: to addresses within a radius and at airports (delivery v1). */
    ListingResponse changeDelivery(UUID actor, UUID listingId, ChangeDeliveryRequest request);

    /** Security deposit v1: the owner sets what renters leave on their card, or none. */
    ListingResponse changeSecurityDeposit(UUID actor, UUID listingId, ChangeSecurityDepositRequest request);

    /** Extra mileage v1: the kilometres a day the car includes and the fee per extra km (own car only). */
    ListingResponse changeMileage(UUID actor, UUID listingId, ChangeMileageRequest request);

    /** The airports hosts may hand cars over at. */
    List<AirportResponse> airports();

    // --- Lifecycle ---

    /** Submits a listing in progress (live at once, or when the host account is activated) or relists it. */
    ListingResponse publish(UUID actor, UUID listingId);

    ListingResponse pause(UUID actor, UUID listingId);

    ListingResponse resume(UUID actor, UUID listingId);

    ListingResponse delist(UUID actor, UUID listingId);

    // --- Reading ---

    /** Public: only active listings, without what only the host may see. */
    PublicListingResponse getListing(UUID listingId);

    /** The host's own listing, in any status. */
    ListingResponse getMine(UUID actor, UUID listingId);

    List<ListingResponse> listingsOf(UUID hostId);

    List<ListingSearchResultResponse> search(ListingSearchRequest request);

    /** Public: active listings without a location (home page rows), filtered and ordered. */
    List<PublicListingResponse> browse(ListingBrowseRequest request);

    /** Public: the cities with matching active listings, most listings first. */
    List<ListingCityResponse> cities(ListingCitiesRequest request);
}
