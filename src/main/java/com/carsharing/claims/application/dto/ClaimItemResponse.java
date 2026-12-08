package com.carsharing.claims.application.dto;

import java.math.BigDecimal;
import java.util.List;

/** One item of a claim, with the damage it points at and its photos as they show now. */
public record ClaimItemResponse(String description, BigDecimal estimate, List<ReportedDamageResponse> damages,
                                List<ClaimPhotoResponse> photos) {
}
