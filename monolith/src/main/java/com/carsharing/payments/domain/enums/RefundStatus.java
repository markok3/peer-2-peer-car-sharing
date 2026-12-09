package com.carsharing.payments.domain.enums;

/** Where a refund is: asked for ({@code PENDING}), paid back ({@code SUCCEEDED}) or refused by the bank. */
public enum RefundStatus {
    PENDING,
    SUCCEEDED,
    FAILED
}
