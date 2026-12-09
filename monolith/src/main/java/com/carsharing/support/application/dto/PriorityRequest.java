package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CasePriority;
import jakarta.validation.constraints.NotNull;

public record PriorityRequest(@NotNull CasePriority priority) {
}
