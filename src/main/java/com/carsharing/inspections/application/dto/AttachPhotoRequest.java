package com.carsharing.inspections.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** A photo of one side of the car or of its seats: a Media image the renter uploaded. */
public record AttachPhotoRequest(@NotNull UUID imageId) {
}
