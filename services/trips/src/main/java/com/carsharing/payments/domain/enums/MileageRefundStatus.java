package com.carsharing.payments.domain.enums;

/** The refund of a disputed mileage charge our team decided (extra mileage v1). */
public enum MileageRefundStatus {
    /** Stored; sent to the provider outside the transaction, or waiting for its answer. */
    PENDING,
    SUCCEEDED,
    /** The provider refused it: our team follows up (a support case). */
    FAILED
}
