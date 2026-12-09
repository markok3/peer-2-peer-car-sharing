package com.carsharing.vehiclecatalog.application.service;

import com.carsharing.vehiclecatalog.application.dto.ModelYearsResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleMakeResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleModelResponse;
import com.carsharing.vehiclecatalog.application.dto.VinDecodingResponse;
import java.util.List;

/**
 * Searching makes, models and model years, and decoding VINs, for the "Your car" step of listing a car.
 */
public interface IVehicleCatalogService {

    ModelYearsResponse modelYears();

    /** Makes offered for the model year, alphabetically. */
    List<VehicleMakeResponse> makes(int year);

    /** Models of the make in the model year, alphabetically, optionally filtered by a search text. */
    List<VehicleModelResponse> models(String make, int year, String query);

    VinDecodingResponse decodeVin(String vin);
}
