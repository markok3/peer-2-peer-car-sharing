package com.carsharing.payments.domain.enums;

/** Who cancelled a charged booking; decides the refund ({@code RefundPolicy}). */
public enum CancellingSide {
    RENTER,
    HOST
}
