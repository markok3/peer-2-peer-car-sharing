package com.carsharing.support.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** The requester has seen the thread up to this entry. */
public record MarkReadRequest(@NotNull @PositiveOrZero Long upToSequence) {
}
