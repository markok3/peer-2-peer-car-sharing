package com.carsharing.vehiclecatalog.application.mapper;

import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.vehiclecatalog.application.dto.ModelYearsResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleMakeResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleModelResponse;
import com.carsharing.vehiclecatalog.application.dto.VinDecodingResponse;
import com.carsharing.vehiclecatalog.domain.model.CatalogMake;
import com.carsharing.vehiclecatalog.domain.model.DecodedVehicle;
import com.carsharing.vehiclecatalog.domain.model.ModelYears;
import com.carsharing.vehiclecatalog.domain.model.Vin;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface VehicleCatalogDtoMapper {

    ModelYearsResponse toResponse(ModelYears years);

    VehicleMakeResponse toResponse(CatalogMake make);

    List<VehicleMakeResponse> toMakeResponses(List<CatalogMake> makes);

    default List<VehicleModelResponse> toModelResponses(List<String> names) {
        return names.stream().map(VehicleModelResponse::new).toList();
    }

    @Mapping(target = "vin", source = "vin.value")
    @Mapping(target = "make", source = "vehicle.make")
    @Mapping(target = "model", source = "vehicle.model")
    @Mapping(target = "year", source = "year")
    @Mapping(target = "yearOutOfRange", source = "yearOutOfRange")
    @Mapping(target = "bodyClass", source = "vehicle.bodyClass")
    @Mapping(target = "fuelType", source = "vehicle.fuelType")
    @Mapping(target = "transmission", source = "vehicle.transmission")
    @Mapping(target = "doors", source = "vehicle.doors")
    @Mapping(target = "seats", source = "vehicle.seats")
    @Mapping(target = "source", source = "vehicle.source")
    VinDecodingResponse toResponse(Vin vin, DecodedVehicle vehicle, Integer year, boolean yearOutOfRange);
}
