package com.carsharing.payments.domain.exception;

import com.carsharing.payments.domain.model.Amount;
import com.carsharing.shared.domain.BusinessRuleViolationException;

/** The renter has an overdue damage claim (claims v3): no new trip payments, and so no bookings, until it is paid. */
public class UnpaidClaimException extends BusinessRuleViolationException {

    public UnpaidClaimException(Amount owed, int claims) {
        super(("You have %s of %s overdue. Pay it in the Resolution centre to book again.").formatted(
                claims == 1 ? "an unpaid damage claim" : claims + " unpaid damage claims", owed));
    }
}
