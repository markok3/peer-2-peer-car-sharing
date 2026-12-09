package com.carsharing.hosts.application.dto;

import com.carsharing.hosts.domain.enums.RestrictionReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Staff suspend or terminate a host account (support v6).
 *
 * @param statement the statement of reasons the host reads: the facts and the rule, in plain words
 */
public record RestrictAccountRequest(@NotNull RestrictionReason reason,
                                     @NotBlank @Size(min = 20, max = 2000) String statement) {
}
