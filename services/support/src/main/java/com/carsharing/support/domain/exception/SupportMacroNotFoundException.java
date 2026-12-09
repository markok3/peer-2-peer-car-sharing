package com.carsharing.support.domain.exception;

import com.carsharing.shared.domain.NotFoundException;

public class SupportMacroNotFoundException extends NotFoundException {

    public SupportMacroNotFoundException(Object id) {
        super("Macro", id);
    }
}
