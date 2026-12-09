package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseStatus;
import jakarta.validation.constraints.NotNull;

/** {@code OPEN}, {@code PENDING}, {@code ON_HOLD} or {@code SOLVED}. */
public record StatusRequest(@NotNull CaseStatus status) {
}
