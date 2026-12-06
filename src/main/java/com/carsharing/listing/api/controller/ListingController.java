package com.carsharing.listing.api.controller;

import com.carsharing.listing.application.dto.ChangePriceRequest;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.ReviseListingRequest;
import com.carsharing.listing.application.service.IListingService;
import com.carsharing.shared.api.ApiHeaders;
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
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only: validates request records, passes them to the service, returns response records.
 * The acting host is passed in the {@code X-Account-Id} header until authentication is added.
 */
@RestController
@RequestMapping("/api/v1/listings")
@RequiredArgsConstructor
public class ListingController {

    private final IListingService listingService;

    @PostMapping
    public ResponseEntity<ListingResponse> create(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor,
                                                  @Valid @RequestBody CreateListingRequest request) {
        ListingResponse listing = listingService.createDraft(actor, request);
        return ResponseEntity.created(URI.create("/api/v1/listings/" + listing.id())).body(listing);
    }

    @GetMapping("/{listingId}")
    public ListingResponse get(@PathVariable UUID listingId) {
        return listingService.getListing(listingId);
    }

    @GetMapping("/mine")
    public List<ListingResponse> mine(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor) {
        return listingService.listingsOf(actor);
    }

    @GetMapping("/search")
    public List<ListingSearchResultResponse> search(@Valid @ModelAttribute ListingSearchRequest request) {
        return listingService.search(request);
    }

    @PutMapping("/{listingId}")
    public ListingResponse revise(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor, @PathVariable UUID listingId,
                                  @Valid @RequestBody ReviseListingRequest request) {
        return listingService.reviseDetails(actor, listingId, request);
    }

    @PutMapping("/{listingId}/daily-price")
    public ListingResponse changeDailyPrice(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor,
                                            @PathVariable UUID listingId,
                                            @Valid @RequestBody ChangePriceRequest request) {
        return listingService.changeDailyPrice(actor, listingId, request);
    }

    @PostMapping("/{listingId}/publication")
    public ListingResponse publish(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor, @PathVariable UUID listingId) {
        return listingService.publish(actor, listingId);
    }

    @PostMapping("/{listingId}/delisting")
    public ListingResponse delist(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor, @PathVariable UUID listingId) {
        return listingService.delist(actor, listingId);
    }
}
