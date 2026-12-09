package com.carsharing.payments.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record ChangeDefaultPaymentMethodRequest(@NotNull UUID paymentMethodId) {
}
