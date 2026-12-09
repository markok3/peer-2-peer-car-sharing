package com.carsharing.media.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * One file the client is about to upload: its media type ({@code image/jpeg}, {@code image/png},
 * {@code image/webp}) and its exact size in bytes.
 */
public record FileToUpload(
        @NotBlank @Size(max = 100) String contentType,
        @Positive long sizeBytes
) {
}
