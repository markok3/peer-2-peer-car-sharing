package com.carsharing.listing.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Step "Safety & quality standards".
 *
 * @param version the standards version the host read (must be the current one)
 */
public record AcknowledgeSafetyStandardsRequest(@NotBlank @Size(max = 20) String version) {
}
