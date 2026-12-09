package com.carsharing.vehiclecatalog.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Objects;

/**
 * A model of a make and the model years it was produced in.
 *
 * @param yearTo {@code null} while the model is still produced
 */
public record CatalogModel(String make, String model, int yearFrom, Integer yearTo) {

    public CatalogModel {
        make = Guard.notBlank(make, "make");
        model = Guard.notBlank(model, "model");
        Guard.isTrue(Objects.isNull(yearTo) || yearTo >= yearFrom, "yearTo must not be before yearFrom");
    }

    public boolean producedIn(int year) {
        return year >= yearFrom && (Objects.isNull(yearTo) || year <= yearTo);
    }
}
