package com.carsharing.accounts.domain.model;

import com.carsharing.shared.domain.Guard;
import org.jmolecules.ddd.types.ValueObject;

public record PersonName(String firstName, String lastName) implements ValueObject {

    public PersonName {
        firstName = Guard.notBlank(firstName, "firstName");
        lastName = Guard.notBlank(lastName, "lastName");
        Guard.isTrue(firstName.length() <= 100 && lastName.length() <= 100, "names must be at most 100 characters");
    }
}
