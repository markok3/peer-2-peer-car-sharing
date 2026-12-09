package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.List;
import java.util.UUID;

/**
 * Damage a renter found that is not in the car's register yet: its photos (Media images, also in the inspection's
 * photos with slot {@code DAMAGE}) and an optional short note. Kept inside the inspection (JSONB); when the inspection
 * is completed it becomes a {@link CarDamage} with the same id.
 *
 * @param damageId    the id the {@link CarDamage} gets
 * @param description the renter's note; {@code null} when none
 */
public record NewDamage(UUID damageId, String description, List<UUID> imageIds) {

    public NewDamage {
        Guard.notNull(damageId, "damageId");
        imageIds = List.copyOf(Guard.notNull(imageIds, "imageIds"));
    }

    public boolean shows(UUID imageId) {
        return imageIds.contains(imageId);
    }
}
