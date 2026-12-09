package com.carsharing.reviews.domain.enums;

/**
 * Why staff took a published review down (Reviews policy, docs/reviews/reviews-v1-plan.md). Disagreeing with the stars
 * is never a reason.
 */
public enum RemovalReason {
    /** Not about this trip, the car or the person (for example about the platform or another trip). */
    IRRELEVANT,
    /** Names, phone numbers, addresses or other personal information. */
    PERSONAL_INFORMATION,
    /** Insults, profanity, threats or explicit content. */
    OFFENSIVE,
    /** Discriminates against a person or group. */
    DISCRIMINATION,
    /** Written or withheld in exchange for something (money, a refund, a better review). */
    EXTORTION,
    /** Breaks the terms of service in another way. */
    OTHER_POLICY_BREACH
}
