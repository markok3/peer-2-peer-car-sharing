package com.carsharing.support.application.dto;

import java.util.UUID;

public record MacroResponse(UUID id, String title, String body, boolean active) {
}
