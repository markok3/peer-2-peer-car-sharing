package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.CarUsage;
import com.carsharing.listing.domain.enums.Feature;
import com.carsharing.listing.domain.enums.ListingStep;
import com.carsharing.listing.domain.enums.MonthlySharingTarget;
import com.carsharing.listing.domain.enums.SharingGoal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A listing in any status. While it is in progress, the parts of the steps not done yet are {@code null}.
 *
 * @param status                        IN_PROGRESS, SUBMITTED, ACTIVE, PAUSED or DELISTED
 * @param completedSteps                the listing's steps the host has done
 * @param nextStep                      where to resume: the first step not done yet, {@code null} when all are done
 * @param photos                        in display order, cover photo first, with their permanent URLs
 * @param photoUrls                     plain photo URLs of listings created without the Media module
 * @param requiredSafetyStandardsVersion the safety and quality standards version to acknowledge
 */
public record ListingResponse(
        UUID id,
        UUID hostId,
        String status,
        CarResponse car,
        CarConditionDto condition,
        LocationDto location,
        Set<SharingGoal> sharingGoals,
        CarUsage carUsage,
        MonthlySharingTarget monthlySharingTarget,
        AvailabilityDto availability,
        MoneyDto dailyPrice,
        RentalTermsDto rentalTerms,
        CarSpecsDto specs,
        Set<Feature> features,
        String description,
        List<CarPhotoDto> photos,
        List<String> photoUrls,
        SafetyStandardsResponse safetyStandards,
        Set<ListingStep> completedSteps,
        ListingStep nextStep,
        String requiredSafetyStandardsVersion
) {
}
