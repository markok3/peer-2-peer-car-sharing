package com.carsharing.inspections.domain.exception;

import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.shared.domain.NotFoundException;

public class CarDamageNotFoundException extends NotFoundException {

    public CarDamageNotFoundException(CarDamageId id) {
        super("Damage", id);
    }
}
