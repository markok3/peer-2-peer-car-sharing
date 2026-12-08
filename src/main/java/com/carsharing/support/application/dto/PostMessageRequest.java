package com.carsharing.support.application.dto;

import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** A message in a case's thread: text, photos (the author's own Media images) or both. */
public record PostMessageRequest(@Size(max = 5000) String text, @Size(max = 10) List<UUID> photoIds) {
}
