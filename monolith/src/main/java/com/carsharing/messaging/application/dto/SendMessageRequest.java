package com.carsharing.messaging.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * A message to send: text, photos or both (at least one of them).
 *
 * @param text     1 to 2000 characters; may be empty when photos are attached
 * @param photoIds Media images (uploaded as {@code PUBLIC} by the sender), in the order to show them; at most 10
 */
public record SendMessageRequest(@Size(max = 2000) String text, @Size(max = 10) List<@NotNull UUID> photoIds) {
}
