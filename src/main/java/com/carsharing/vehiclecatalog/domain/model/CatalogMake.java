package com.carsharing.vehiclecatalog.domain.model;

import com.carsharing.shared.domain.Guard;
import java.util.Objects;

/**
 * A make the catalog offers.
 *
 * @param name      as shown to hosts ("Škoda")
 * @param vpicName  the make's name in NHTSA vPIC, {@code null} when vPIC does not know it (then only curated models
 *                  are offered)
 */
public record CatalogMake(String name, String vpicName) {

    public CatalogMake {
        name = Guard.notBlank(name, "name");
        vpicName = (Objects.isNull(vpicName) || vpicName.isBlank()) ? null : vpicName.strip();
    }

    public boolean inVpic() {
        return Objects.nonNull(vpicName);
    }
}
