package com.carsharing.listing.domain.enums;

/** Why our team took a listing off the platform (support v6). */
public enum ListingRemovalReason {
    /** The car isn't safe to drive (reports, failed inspection, recalls ignored). */
    UNSAFE_CAR,
    /** The listing doesn't show the real car (photos, details, price tricks). */
    MISLEADING_LISTING,
    /** The car or listing is used for fraud. */
    FRAUD,
    /** Anything else against our rules for listings. */
    POLICY_BREACH,
    OTHER
}
