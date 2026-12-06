package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/**
 * The host committed, for this car, to the platform's safety and quality standards (maintenance, open recalls
 * fixed, clean and roadworthy, no smoking). Which version and when.
 */
@Embeddable
public record SafetyStandardsAcknowledgement(String version, LocalDate acknowledgedOn) {

    public static final String CURRENT_VERSION = "2026-12";

    public SafetyStandardsAcknowledgement {
        version = Guard.notBlank(version, "safety standards version");
        Guard.notNull(acknowledgedOn, "safety standards acknowledgedOn");
    }

    public static SafetyStandardsAcknowledgement acknowledge(String version, LocalDate today) {
        Guard.isTrue(CURRENT_VERSION.equals(version),
                "Only the current safety and quality standards (version %s) can be acknowledged"
                        .formatted(CURRENT_VERSION));
        return new SafetyStandardsAcknowledgement(version, today);
    }

    public boolean isCurrent() {
        return CURRENT_VERSION.equals(version);
    }
}
