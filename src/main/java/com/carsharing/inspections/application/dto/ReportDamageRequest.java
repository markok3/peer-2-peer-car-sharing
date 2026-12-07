package com.carsharing.inspections.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * The damage step: none found, or the car's known damage that is still there (register ids) and/or new damage.
 */
public record ReportDamageRequest(
        @NotNull Boolean damageFound,
        @Size(max = 50) List<@NotNull UUID> stillThereIds,
        @Size(max = 8) List<@Valid @NotNull NewDamageRequest> newDamages
) {
}
