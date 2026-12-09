package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param version the agreement version the host read and accepts (must be the current one)
 */
public record AcceptAgreementRequest(@NotBlank @Size(max = 20) String version) {
}
