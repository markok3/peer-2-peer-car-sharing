package com.carsharing.reviews.application.dto;

import java.time.Instant;
import java.util.UUID;

/** A trip the caller has not reviewed yet and still can. */
public record ReviewToWriteResponse(UUID bookingId, String carName, String counterpartName, Instant closesAt,
                                    boolean counterpartHasWritten) {
}
