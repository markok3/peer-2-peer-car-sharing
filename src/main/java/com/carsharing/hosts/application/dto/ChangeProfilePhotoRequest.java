package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** @param imageId a ready image the host uploaded through the Media module */
public record ChangeProfilePhotoRequest(@NotNull UUID imageId) {
}
