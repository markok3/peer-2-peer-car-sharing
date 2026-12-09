package com.carsharing.payments.domain.exception;

import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.shared.domain.NotFoundException;

public class SavedCardNotFoundException extends NotFoundException {

    public SavedCardNotFoundException(SavedCardId id) {
        super("Payment method", id);
    }
}
