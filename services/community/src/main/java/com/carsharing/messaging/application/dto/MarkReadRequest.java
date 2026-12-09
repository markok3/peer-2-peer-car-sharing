package com.carsharing.messaging.application.dto;

import jakarta.validation.constraints.PositiveOrZero;

/** The caller has seen every message up to this sequence. */
public record MarkReadRequest(@PositiveOrZero long upToSequence) {
}
