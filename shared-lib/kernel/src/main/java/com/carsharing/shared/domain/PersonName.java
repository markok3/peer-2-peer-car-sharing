package com.carsharing.shared.domain;

import jakarta.persistence.Embeddable;

/** First and last name. Shared by renters and hosts. */
@Embeddable
public record PersonName(String firstName, String lastName) {

    public PersonName {
        firstName = Guard.notBlank(firstName, "firstName");
        lastName = Guard.notBlank(lastName, "lastName");
        Guard.isTrue(firstName.length() <= 100 && lastName.length() <= 100, "names must be at most 100 characters");
    }
}
