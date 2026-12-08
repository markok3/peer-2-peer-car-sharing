package com.carsharing.listing.application.dto;

import jakarta.validation.constraints.Size;

/** Staff restore a removed listing, with an optional note to the host (support v6). */
public record RestoreListingRequest(@Size(max = 1000) String note) {
}
