package com.carsharing.listing.api.controller;

import com.carsharing.listing.application.dto.RemoveListingRequest;
import com.carsharing.listing.application.dto.RestoreListingRequest;
import com.carsharing.listing.application.dto.StaffListingResponse;
import com.carsharing.listing.application.dto.StaffListingSearchResponse;
import com.carsharing.listing.application.service.IListingStaffService;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Back office for listings (support v6). HTTP only; staff tokens only ({@code /api/v1/admin/**}); every call is in the
 * staff audit log.
 */
@RestController
@RequestMapping("/api/v1/admin/listings")
@RequiredArgsConstructor
public class ListingAdminController {

    private final IListingStaffService listingStaffService;

    @GetMapping
    public StaffListingSearchResponse search(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) UUID hostId,
                                             @RequestParam(required = false) ListingStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return listingStaffService.search(q, hostId, status, page, size);
    }

    @GetMapping("/{listingId}")
    public StaffListingResponse get(@PathVariable UUID listingId) {
        return listingStaffService.get(listingId);
    }

    @PostMapping("/{listingId}/removal")
    public StaffListingResponse remove(@PathVariable UUID listingId, @CurrentAccount UUID staff,
                                       @Valid @RequestBody RemoveListingRequest request) {
        return listingStaffService.remove(listingId, staff, request);
    }

    @PostMapping("/{listingId}/restoration")
    public StaffListingResponse restore(@PathVariable UUID listingId, @CurrentAccount UUID staff,
                                        @Valid @RequestBody RestoreListingRequest request) {
        return listingStaffService.restore(listingId, staff, request);
    }
}
