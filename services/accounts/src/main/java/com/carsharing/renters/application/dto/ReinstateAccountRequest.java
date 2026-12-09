package com.carsharing.renters.application.dto;

import jakarta.validation.constraints.Size;

/** Staff lift a suspension or termination (support v6); the note is optional and the renter reads it. */
public record ReinstateAccountRequest(@Size(max = 1000) String note) {
}
