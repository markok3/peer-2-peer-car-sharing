package com.carsharing.support.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MacroRequest(@NotBlank @Size(max = 80) String title, @NotBlank @Size(max = 5000) String body) {
}
