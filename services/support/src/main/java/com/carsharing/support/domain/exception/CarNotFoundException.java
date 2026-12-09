package com.carsharing.support.domain.exception;

import com.carsharing.shared.domain.NotFoundException;
import java.util.UUID;

/** The car a case should be about doesn't exist (support v6). */
public class CarNotFoundException extends NotFoundException {

    public CarNotFoundException(UUID listingId) {
        super("Car", listingId);
    }
}
