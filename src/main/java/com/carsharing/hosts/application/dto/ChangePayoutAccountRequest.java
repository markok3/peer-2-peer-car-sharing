package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePayoutAccountRequest(
        @NotBlank @Size(max = 42) String iban,
        @NotBlank @Size(max = 200) String accountHolder
) {
}
