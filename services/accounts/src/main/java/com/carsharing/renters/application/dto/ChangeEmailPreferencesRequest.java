package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.NotNull;

public record ChangeEmailPreferencesRequest(
        @NotNull Boolean tripUpdates,
        @NotNull Boolean tipsAndOffers
) {
}
