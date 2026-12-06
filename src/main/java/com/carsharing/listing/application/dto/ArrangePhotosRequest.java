package com.carsharing.listing.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Step "Car photos": ids of images uploaded through the Media module, in display order (cover photo first).
 */
public record ArrangePhotosRequest(@NotNull @Size(max = 20) List<@NotNull UUID> photoIds) {
}
