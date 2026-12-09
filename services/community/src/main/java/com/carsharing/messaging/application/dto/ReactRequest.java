package com.carsharing.messaging.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** One of the offered reactions: 👍 ❤️ 😂 😮 😢 🙏. */
public record ReactRequest(@NotBlank @Size(max = 16) String emoji) {
}
