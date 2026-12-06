package com.carsharing.hosts.application.dto;

import java.util.UUID;

/**
 * @param requiredAgreementVersion the contractor agreement version the host must accept before activation
 */
public record HostAccountResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String status,
        PayoutAccountResponse payoutAccount,
        ContractorAgreementResponse agreement,
        String requiredAgreementVersion
) {
}
