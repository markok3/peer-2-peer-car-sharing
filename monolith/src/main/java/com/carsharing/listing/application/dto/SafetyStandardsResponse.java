package com.carsharing.listing.application.dto;

import java.time.LocalDate;

public record SafetyStandardsResponse(String version, LocalDate acknowledgedOn) {
}
