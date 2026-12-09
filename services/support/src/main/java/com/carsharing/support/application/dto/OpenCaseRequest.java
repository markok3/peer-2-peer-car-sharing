package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseTopic;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * A renter or host asks for help. {@code bookingId}: the trip it is about, if any. {@code listingId}: hosts only, one of
 * their cars it is about (support v6). {@code photoIds}: the requester's own Media images shown with the message.
 */
public record OpenCaseRequest(
        @NotNull CaseTopic topic,
        @NotBlank @Size(min = 3, max = 120) String subject,
        UUID bookingId,
        @NotBlank @Size(max = 5000) String message,
        UUID listingId,
        @Size(max = 10) List<UUID> photoIds) {
}
