package com.carsharing.vehiclecatalog.api.controller;

import com.carsharing.vehiclecatalog.application.dto.ModelYearsResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleMakeResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleModelResponse;
import com.carsharing.vehiclecatalog.application.dto.VinDecodingResponse;
import com.carsharing.vehiclecatalog.application.service.IVehicleCatalogService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Makes, models, model years and VIN decoding for the "Your car" step. Read-only; any logged-in account may call it.
 */
@RestController
@RequestMapping("/api/v1/vehicle-catalog")
@RequiredArgsConstructor
public class VehicleCatalogController {

    private final IVehicleCatalogService catalog;

    @GetMapping("/model-years")
    public ModelYearsResponse modelYears() {
        return catalog.modelYears();
    }

    @GetMapping("/makes")
    public List<VehicleMakeResponse> makes(@RequestParam int year) {
        return catalog.makes(year);
    }

    @GetMapping("/models")
    public List<VehicleModelResponse> models(@RequestParam String make, @RequestParam int year,
                                             @RequestParam(required = false) String query) {
        return catalog.models(make, year, query);
    }

    @GetMapping("/vins/{vin}")
    public VinDecodingResponse decodeVin(@PathVariable String vin) {
        return catalog.decodeVin(vin);
    }
}
