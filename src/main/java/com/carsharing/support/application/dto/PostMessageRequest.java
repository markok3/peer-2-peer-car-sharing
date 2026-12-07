package com.carsharing.support.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A message in a case's thread. */
public record PostMessageRequest(@NotBlank @Size(max = 5000) String text) {
}
