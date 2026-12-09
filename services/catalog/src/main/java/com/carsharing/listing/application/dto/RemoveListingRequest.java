package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.ListingRemovalReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Staff remove a listing: why, and the statement of reasons the host gets (support v6). */
public record RemoveListingRequest(@NotNull ListingRemovalReason reason,
                                   @NotBlank @Size(min = 20, max = 2000) String statement) {
}
