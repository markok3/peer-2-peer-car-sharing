package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.RequesterKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** An agent opens a case for a renter or host, with a first message to them; about a trip or a car if given. */
public record StaffOpenCaseRequest(
        @NotNull RequesterKind requesterKind,
        @NotNull UUID requesterId,
        @NotNull CaseTopic topic,
        @NotBlank @Size(min = 3, max = 120) String subject,
        UUID bookingId,
        @NotBlank @Size(max = 5000) String message,
        UUID listingId) {
}
