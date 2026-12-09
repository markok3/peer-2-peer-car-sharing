package com.carsharing.hosts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/**
 * The independent contractor agreement a host accepted: which version and when.
 * A host can only be activated with the {@link #CURRENT_VERSION current} version accepted.
 */
@Embeddable
public record ContractorAgreement(String version, LocalDate acceptedOn) {

    public static final String CURRENT_VERSION = "2026-12";

    public ContractorAgreement {
        version = Guard.notBlank(version, "agreement version");
        Guard.notNull(acceptedOn, "agreement acceptedOn");
    }

    public static ContractorAgreement accept(String version, LocalDate today) {
        Guard.isTrue(CURRENT_VERSION.equals(version),
                "Only the current contractor agreement (version %s) can be accepted".formatted(CURRENT_VERSION));
        return new ContractorAgreement(version, today);
    }

    public boolean isCurrent() {
        return CURRENT_VERSION.equals(version);
    }
}
