package com.carsharing.payments.domain.enums;

/**
 * Where a renter's dispute of a charge (a chargeback, or an inquiry before one) is: open until the bank decides, then
 * won (the money stays with us) or lost (the bank took it back for the renter). A closed dispute never reopens.
 */
public enum DisputeStatus {
    OPEN,
    WON,
    LOST;

    public boolean isClosed() {
        return this != OPEN;
    }
}
