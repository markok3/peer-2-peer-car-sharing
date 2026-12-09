package com.carsharing.support.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** How the requester rates the help: 1 to 5 stars and an optional comment. */
public record RateRequest(@NotNull @Min(1) @Max(5) Integer rating, @Size(max = 1000) String comment) {
}
