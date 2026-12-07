package com.carsharing.inspections.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Damage found (with 1 to 8 photos and an optional note) or none.
 */
public record ReportDamageRequest(
        @NotNull Boolean damageFound,
        @Size(max = 500) String description,
        @Size(max = 8) List<@NotNull UUID> imageIds
) {
}
