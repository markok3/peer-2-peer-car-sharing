package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** The renter pays a damage claim with one of their saved cards (claims v2). */
public record PayClaimRequest(@NotNull UUID paymentMethodId) {
}
