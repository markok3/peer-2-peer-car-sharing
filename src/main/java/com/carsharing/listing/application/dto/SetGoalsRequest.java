package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.CarUsage;
import com.carsharing.listing.domain.enums.SharingGoal;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** Step "Your goals". */
public record SetGoalsRequest(@NotEmpty Set<SharingGoal> goals, @NotNull CarUsage carUsage) {
}
