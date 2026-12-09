package com.carsharing.balances.domain.enums;

/** What fact a ledger entry records (payments plan v3, section 4.1). */
public enum EntryType {
    /** The renter was charged: the money is ours at the provider, split into our fee and the host's pending share. */
    TRIP_CHARGED,
    /** The host's share became available (3 days after the trip). */
    EARNING_RELEASED,
    /** Money went back to the renter: taken back from the fee and the host's share. */
    TRIP_REFUNDED,
    /** The host's share was sent to their payout account (slice 5). */
    PAYOUT_SENT,
    /** A renter's bank disputed a charge and took the money until it decides: held against the host's trip. */
    DISPUTE_OPENED,
    /** The bank decided for us: the disputed money is back. */
    DISPUTE_WON,
    /** The bank decided for the renter: the platform bears the loss, the host keeps their share. */
    DISPUTE_LOST,
    /** The payment provider's fee for a transaction (or a fee it gave back), from its records. */
    PROVIDER_FEE,
    /** Our support team gave money back as a gesture (support v6): the platform bears it, the host's share stays. */
    GOODWILL_REFUNDED,
    /** A renter paid for a damage claim (claims v2): all of it is the host's, pending like a trip's share. */
    CLAIM_PAID,
    /**
     * A renter left a damage claim unpaid for too long (claims v3): the platform's protection fund pays the host,
     * pending like a trip's share. The renter still owes it.
     */
    CLAIM_COVERED,
    /** The renter paid a claim the protection fund had already covered (claims v3): the fund gets it back. */
    CLAIM_RECOVERED,
    /**
     * A renter's security deposit was taken from their card for a damage claim (security deposit v1): we hold it for
     * the renter until the claim is settled.
     */
    DEPOSIT_CAPTURED,
    /** Part or all of a taken deposit paid the damage claim: it is the host's, pending like a trip's share. */
    DEPOSIT_APPLIED,
    /** What the claim didn't need of a taken deposit went back to the renter's card. */
    DEPOSIT_REFUNDED,
    /**
     * A renter paid for a trip's extra kilometres (extra mileage v1): split like a trip's charge into our fee and the
     * host's pending share.
     */
    MILEAGE_CHARGED,
    /** Part or all of a mileage charge went back to the renter after a dispute: taken back like a trip refund. */
    MILEAGE_REFUNDED,
    /** A correction by staff (staff tools come later). */
    ADJUSTMENT
}
