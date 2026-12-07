package com.carsharing.inspections.application.dto;

import java.util.List;
import java.util.UUID;

/** A new damage of an inspection; its photos are among the inspection's photos (slot {@code DAMAGE}). */
public record NewDamageResponse(UUID damageId, String description, List<UUID> imageIds) {
}
