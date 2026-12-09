package com.carsharing.payments.application.dto;

import java.util.UUID;

/**
 * A trip's extra-kilometre charge for our team (extra mileage v1): what both sides see, plus who decided, the
 * attempts and why a refund failed.
 */
public record StaffMileageChargeResponse(MileageChargeResponse charge, int attempts, boolean autoChargeAllowed,
                                         UUID decidedBy, String refundFailure) {
}
