package com.carsharing.inspections.application.dto;

import jakarta.validation.constraints.Size;

/** The host marks a damage as repaired, with an optional note ("New bumper fitted"). */
public record RepairDamageRequest(@Size(max = 500) String note) {
}
