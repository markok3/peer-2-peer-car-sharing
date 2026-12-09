package com.carsharing.listing.api.controller;

import com.carsharing.listing.ListedCarSnapshot;
import com.carsharing.listing.ListedCars;
import com.carsharing.shared.domain.NotFoundException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Listing's open host service {@link ListedCars} over HTTP, for other services (migration step 7: the support service
 * asks it about a case's car). Read-only, one hop: it answers from Listing's own data. Only a service token of the
 * {@code services} realm reaches it ({@code /internal/**}, D13); the gateway never routes it. The answer is Listing's
 * published language, {@link ListedCarSnapshot}, as in-process callers get it.
 */
@RestController
@RequestMapping("/internal/v1/listed-cars")
@RequiredArgsConstructor
public class InternalListedCarsController {

    private final ListedCars listedCars;

    /** The listing in whatever status ({@link ListedCars#carOnRecord}); 404 when there is no such listing. */
    @GetMapping("/{listingId}")
    public ListedCarSnapshot carOnRecord(@PathVariable UUID listingId) {
        return listedCars.carOnRecord(listingId).orElseThrow(() -> new NotFoundException("Listing", listingId));
    }
}
