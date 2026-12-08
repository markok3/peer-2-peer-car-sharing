package com.carsharing.claims.domain.exception;

import com.carsharing.claims.domain.model.ClaimId;
import com.carsharing.shared.domain.NotFoundException;

/** No damage claim has this id. */
public class DamageClaimNotFoundException extends NotFoundException {

    public DamageClaimNotFoundException(ClaimId id) {
        super("Damage claim", id);
    }
}
