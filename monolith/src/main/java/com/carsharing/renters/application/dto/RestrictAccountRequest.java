package com.carsharing.renters.application.dto;

import com.carsharing.renters.domain.enums.RestrictionReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Staff suspend or terminate a renter account (support v6).
 *
 * @param statement the statement of reasons the renter reads: the facts and the rule, in plain words
 */
public record RestrictAccountRequest(@NotNull RestrictionReason reason,
                                     @NotBlank @Size(min = 20, max = 2000) String statement) {
}
