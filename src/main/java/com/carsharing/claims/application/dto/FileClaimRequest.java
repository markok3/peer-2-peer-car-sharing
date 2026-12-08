package com.carsharing.claims.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** The host files a damage claim about one of their trips. */
public record FileClaimRequest(
        @NotNull UUID bookingId,
        @NotEmpty @Size(max = 10) List<@Valid @NotNull ClaimItemRequest> items
) {
}
