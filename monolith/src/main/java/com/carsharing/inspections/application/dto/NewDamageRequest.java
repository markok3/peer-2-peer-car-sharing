package com.carsharing.inspections.application.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** One new damage: 1 to 8 photos (Media images the renter uploaded) and an optional short note. */
public record NewDamageRequest(
        @Size(max = 500) String description,
        @NotEmpty @Size(max = 8) List<@NotNull UUID> imageIds
) {
}
