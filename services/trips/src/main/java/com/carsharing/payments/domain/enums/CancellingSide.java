package com.carsharing.payments.domain.enums;

/** Who cancelled a charged booking; decides the refund ({@code RefundPolicy}). SUPPORT: our team (support v6). */
public enum CancellingSide {
    RENTER,
    HOST,
    SUPPORT
}
