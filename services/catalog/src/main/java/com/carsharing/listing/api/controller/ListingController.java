package com.carsharing.listing.api.controller;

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
import com.carsharing.listing.application.service.IListingService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only: validates request records, passes them to the service, returns response records.
 * The acting host comes from the access token ({@code @CurrentAccount}). Spring Security lets anyone search
 * and read active listings, and only hosts (realm {@code hosts}) see their own and change them; ownership is
 * checked by {@code Listing}.
 */
@RestController
@RequestMapping("/api/v1/listings")
@RequiredArgsConstructor
public class ListingController {

    private final IListingService listingService;

    // --- Listing a car step by step ("List your car") ---

    /** Starts listing a car: an empty listing in progress, filled in by the step endpoints below. */
    @PostMapping("/drafts")
    public ResponseEntity<ListingResponse> start(@CurrentAccount UUID actor) {
        ListingResponse listing = listingService.start(actor);
        return ResponseEntity.created(URI.create("/api/v1/listings/mine/" + listing.id())).body(listing);
    }

    @PutMapping("/{listingId}/car")
    public ListingResponse describeCar(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                       @Valid @RequestBody DescribeCarRequest request) {
        return listingService.describeCar(actor, listingId, request);
    }

    @PutMapping("/{listingId}/goals")
    public ListingResponse setGoals(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                    @Valid @RequestBody SetGoalsRequest request) {
        return listingService.setGoals(actor, listingId, request);
    }

    @PutMapping("/{listingId}/monthly-trips")
    public ListingResponse setMonthlyTrips(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                           @Valid @RequestBody SetMonthlyTripsRequest request) {
        return listingService.setMonthlyTrips(actor, listingId, request);
    }

    @PutMapping("/{listingId}/availability")
    public ListingResponse setAvailability(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                           @Valid @RequestBody SetAvailabilityRequest request) {
        return listingService.setAvailability(actor, listingId, request);
    }

    @PutMapping("/{listingId}/vehicle-details")
    public ListingResponse describeVehicle(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                           @Valid @RequestBody DescribeVehicleRequest request) {
        return listingService.describeVehicle(actor, listingId, request);
    }

    @PutMapping("/{listingId}/photos")
    public ListingResponse arrangePhotos(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                         @Valid @RequestBody ArrangePhotosRequest request) {
        return listingService.arrangePhotos(actor, listingId, request);
    }

    @PostMapping("/{listingId}/safety-standards-acknowledgement")
    public ListingResponse acknowledgeSafetyStandards(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                                      @Valid @RequestBody AcknowledgeSafetyStandardsRequest request) {
        return listingService.acknowledgeSafetyStandards(actor, listingId, request);
    }

    // --- Creating in one go (API clients, demo data) ---

    @PostMapping
    public ResponseEntity<ListingResponse> create(@CurrentAccount UUID actor,
                                                  @Valid @RequestBody CreateListingRequest request) {
        ListingResponse listing = listingService.createDraft(actor, request);
        return ResponseEntity.created(URI.create("/api/v1/listings/mine/" + listing.id())).body(listing);
    }

    @PutMapping("/{listingId}/daily-price")
    public ListingResponse changeDailyPrice(@CurrentAccount UUID actor,
                                            @PathVariable UUID listingId,
                                            @Valid @RequestBody ChangePriceRequest request) {
        return listingService.changeDailyPrice(actor, listingId, request);
    }

    /** Delivery v1: to the renter's address within a radius, and airport handovers, each with the host's fees. */
    @PutMapping("/{listingId}/delivery")
    public ListingResponse changeDelivery(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                          @Valid @RequestBody ChangeDeliveryRequest request) {
        return listingService.changeDelivery(actor, listingId, request);
    }

    /** Security deposit v1: what renters leave on their card for this car ({@code amount: null} for none). */
    @PutMapping("/{listingId}/security-deposit")
    public ListingResponse changeSecurityDeposit(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                                 @Valid @RequestBody ChangeSecurityDepositRequest request) {
        return listingService.changeSecurityDeposit(actor, listingId, request);
    }

    /**
     * Extra mileage v1: the kilometres a day the car includes and the fee per extra km
     * ({@code dailyMileageLimit: null} for unlimited).
     */
    @PutMapping("/{listingId}/mileage")
    public ListingResponse changeMileage(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                         @Valid @RequestBody ChangeMileageRequest request) {
        return listingService.changeMileage(actor, listingId, request);
    }

    /** The airports hosts may hand cars over at (public). */
    @GetMapping("/airports")
    public List<AirportResponse> airports() {
        return listingService.airports();
    }

    // --- Lifecycle ---

    /** "Submit your listing": goes live, or waits for the host account's activation. Also relists. */
    @PostMapping("/{listingId}/publication")
    public ListingResponse publish(@CurrentAccount UUID actor, @PathVariable UUID listingId) {
        return listingService.publish(actor, listingId);
    }

    @PostMapping("/{listingId}/pause")
    public ListingResponse pause(@CurrentAccount UUID actor, @PathVariable UUID listingId) {
        return listingService.pause(actor, listingId);
    }

    @PostMapping("/{listingId}/resumption")
    public ListingResponse resume(@CurrentAccount UUID actor, @PathVariable UUID listingId) {
        return listingService.resume(actor, listingId);
    }

    @PostMapping("/{listingId}/delisting")
    public ListingResponse delist(@CurrentAccount UUID actor, @PathVariable UUID listingId) {
        return listingService.delist(actor, listingId);
    }

    // --- Reading ---

    /** Public: an active listing without what only its host may see. */
    @GetMapping("/{listingId}")
    public PublicListingResponse get(@PathVariable UUID listingId) {
        return listingService.getListing(listingId);
    }

    @GetMapping("/mine")
    public List<ListingResponse> mine(@CurrentAccount UUID actor) {
        return listingService.listingsOf(actor);
    }

    @GetMapping("/mine/{listingId}")
    public ListingResponse mine(@CurrentAccount UUID actor, @PathVariable UUID listingId) {
        return listingService.getMine(actor, listingId);
    }

    @GetMapping("/search")
    public List<ListingSearchResultResponse> search(@Valid @ModelAttribute ListingSearchRequest request) {
        return listingService.search(request);
    }

    /** Active listings without a location, for example the home page rows. */
    @GetMapping("/browse")
    public List<PublicListingResponse> browse(@Valid @ModelAttribute ListingBrowseRequest request) {
        return listingService.browse(request);
    }

    /** Cities with active listings, most listings first. */
    @GetMapping("/cities")
    public List<ListingCityResponse> cities(@Valid @ModelAttribute ListingCitiesRequest request) {
        return listingService.cities(request);
    }
}
