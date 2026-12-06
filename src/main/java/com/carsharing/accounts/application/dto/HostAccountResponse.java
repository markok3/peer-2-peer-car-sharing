package com.carsharing.accounts.application.dto;

import java.util.UUID;

public record HostAccountResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String status
) {
}
