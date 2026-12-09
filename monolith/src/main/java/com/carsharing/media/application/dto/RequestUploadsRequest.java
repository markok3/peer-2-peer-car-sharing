package com.carsharing.media.application.dto;

import com.carsharing.media.domain.enums.ImageAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Announces one or more files (for example all photos of a car at once). Every file gets its own image and upload
 * ticket, returned in the same order. All files are checked first: if one is not acceptable, no ticket is issued.
 */
public record RequestUploadsRequest(
        @NotNull ImageAccess access,
        @NotEmpty @Size(max = MAX_FILES) List<@Valid @NotNull FileToUpload> files
) {

    /** Same as the most photos a listing can have. */
    public static final int MAX_FILES = 20;
}
