package com.carsharing.vehiclecatalog.application.port;

import com.carsharing.vehiclecatalog.domain.model.CatalogMake;
import com.carsharing.vehiclecatalog.domain.model.CatalogModel;
import java.util.List;
import java.util.Optional;

/**
 * The reference data shipped with the application: the makes offered, models that the online source lacks (mostly
 * European ones) and the manufacturer codes of VINs.
 */
public interface ICuratedCatalog {

    List<CatalogMake> makes();

    List<CatalogModel> modelsOf(String make);

    /** The make whose manufacturer code (first three VIN characters) this is. */
    Optional<String> makeOfWmi(String wmi);
}
