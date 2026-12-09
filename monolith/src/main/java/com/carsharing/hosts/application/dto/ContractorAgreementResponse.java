package com.carsharing.hosts.application.dto;

import java.time.LocalDate;

public record ContractorAgreementResponse(String version, LocalDate acceptedOn) {
}
