package com.carsharing.favourites.api.controller;

import com.carsharing.favourites.application.dto.FavouriteResponse;
import com.carsharing.favourites.application.service.IFavouriteService;
import com.carsharing.shared.security.CurrentAccount;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. The calling renter's favourites (RENTER only, {@code SecurityConfig}); a favourite is addressed by the
 * car's listing id. {@code PUT} saves and {@code DELETE} removes; both are idempotent, so the heart can be toggled
 * optimistically and retried. Removing keeps the row (a state change, never a hard delete).
 */
@RestController
@RequestMapping("/api/v1/favourites")
@RequiredArgsConstructor
public class FavouriteController {

    private final IFavouriteService favouriteService;

    @GetMapping
    public List<FavouriteResponse> mine(@CurrentAccount UUID renter) {
        return favouriteService.favouritesOf(renter);
    }

    /** Only the listing ids of the saved cars, to fill in the hearts on cards, map pins and car pages. */
    @GetMapping("/listing-ids")
    public List<UUID> savedListingIds(@CurrentAccount UUID renter) {
        return favouriteService.savedListingIds(renter);
    }

    @PutMapping("/{listingId}")
    public FavouriteResponse save(@CurrentAccount UUID renter, @PathVariable UUID listingId) {
        return favouriteService.save(renter, listingId);
    }

    @DeleteMapping("/{listingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@CurrentAccount UUID renter, @PathVariable UUID listingId) {
        favouriteService.remove(renter, listingId);
    }
}
