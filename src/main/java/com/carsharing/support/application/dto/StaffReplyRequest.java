package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * An agent's public reply. {@code then}: the case's status after it, {@code PENDING} (waiting for the requester,
 * the default), {@code OPEN}, {@code ON_HOLD} or {@code SOLVED}.
 */
public record StaffReplyRequest(@NotBlank @Size(max = 5000) String text, CaseStatus then) {
}
