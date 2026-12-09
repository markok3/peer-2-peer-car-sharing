package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.CaseStatus;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * An agent's public reply. {@code then}: the case's status after it, {@code PENDING} (waiting for the requester,
 * the default), {@code OPEN}, {@code ON_HOLD} or {@code SOLVED}. Text, photos (the agent's own Media images) or both.
 */
public record StaffReplyRequest(@Size(max = 5000) String text, CaseStatus then, @Size(max = 10) List<UUID> photoIds) {
}
