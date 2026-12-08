package com.carsharing.hosts.application.dto;

import java.util.Set;
import java.time.Instant;
import java.util.UUID;

/**
 * @param profilePhoto             with its permanent URLs, {@code null} until the host adds one
 * @param phoneNumber              the verified mobile number, {@code null} until verified
 * @param missingForActivation     what is still needed before activation: PROFILE_PHOTO, PHONE_NUMBER,
 *                                 PAYOUT_ACCOUNT (a ready payout account, see {@code /balances/me/payout-account}),
 *                                 CONTRACTOR_AGREEMENT
 * @param requiredAgreementVersion the contractor agreement version the host must accept before activation
 * @param emailPreferences         the optional emails the host wants
 * @param smsPreferences           the optional text messages the host wants on their verified mobile number
 * @param pendingEmail             a new email waiting for confirmation, {@code null} when none is
 * @param pendingEmailExpiresAt    when its confirmation link stops working
 */
public record HostAccountResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String status,
        ProfilePhotoResponse profilePhoto,
        String phoneNumber,
        ContractorAgreementResponse agreement,
        Set<String> missingForActivation,
        String requiredAgreementVersion,
        EmailPreferencesResponse emailPreferences,
        SmsPreferencesResponse smsPreferences,
        String pendingEmail,
        Instant pendingEmailExpiresAt,
        AccountRestrictionResponse restriction
) {
}
