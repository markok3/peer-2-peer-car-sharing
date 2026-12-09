package com.carsharing.vehiclecatalog.application.service.impl;

import com.carsharing.vehiclecatalog.application.dto.ModelYearsResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleMakeResponse;
import com.carsharing.vehiclecatalog.application.dto.VehicleModelResponse;
import com.carsharing.vehiclecatalog.application.dto.VinDecodingResponse;
import com.carsharing.vehiclecatalog.application.mapper.VehicleCatalogDtoMapper;
import com.carsharing.vehiclecatalog.application.port.ICuratedCatalog;
import com.carsharing.vehiclecatalog.application.port.IVehicleDataSource;
import com.carsharing.vehiclecatalog.application.service.IVehicleCatalogService;
import com.carsharing.vehiclecatalog.domain.model.CatalogMake;
import com.carsharing.vehiclecatalog.domain.model.CatalogModel;
import com.carsharing.vehiclecatalog.domain.model.DecodedVehicle;
import com.carsharing.vehiclecatalog.domain.model.ModelYears;
import com.carsharing.vehiclecatalog.domain.model.Vin;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import java.text.Collator;
import java.time.Clock;
import java.time.Year;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Combines the curated catalog with the online source (vPIC): curated makes, models from both (duplicates removed),
 * and VIN decoding by vPIC with the manufacturer code as fallback for the make. Stateless.
 */
@Service
@RequiredArgsConstructor
public class VehicleCatalogServiceImpl implements IVehicleCatalogService {

    private static final Collator NAMES = Collator.getInstance(Locale.ROOT);

    static {
        NAMES.setStrength(Collator.PRIMARY); // "Skoda" and "Škoda", "golf" and "Golf" are the same name
    }

    private final ICuratedCatalog curated;
    private final IVehicleDataSource online;
    private final VehicleCatalogDtoMapper mapper;
    private final Clock clock;

    @Override
    public ModelYearsResponse modelYears() {
        return mapper.toResponse(offered());
    }

    @Override
    public List<VehicleMakeResponse> makes(int year) {
        offered().ensureContains(year);
        List<CatalogMake> makes = curated.makes().stream()
                .filter(make -> make.inVpic() || curated.modelsOf(make.name()).stream()
                        .anyMatch(model -> model.producedIn(year)))
                .sorted(Comparator.comparing(CatalogMake::name, NAMES))
                .toList();
        return mapper.toMakeResponses(makes);
    }

    @Override
    public List<VehicleModelResponse> models(String makeName, int year, String query) {
        offered().ensureContains(year);
        CatalogMake make = findMake(makeName);
        Stream<String> curatedModels = curated.modelsOf(make.name()).stream()
                .filter(model -> model.producedIn(year))
                .map(CatalogModel::model);
        Stream<String> onlineModels = make.inVpic() ? online.modelsOf(make.vpicName(), year).stream() : Stream.empty();
        String search = Objects.requireNonNullElse(query, "").strip().toLowerCase(Locale.ROOT);
        Map<String, String> unique = new TreeMap<>(NAMES);
        Stream.concat(curatedModels, onlineModels)
                .map(String::strip)
                .filter(name -> !name.isEmpty())
                .filter(name -> search.isEmpty() || name.toLowerCase(Locale.ROOT).contains(search))
                .forEach(name -> unique.putIfAbsent(name, name));
        return mapper.toModelResponses(List.copyOf(unique.values()));
    }

    @Override
    public VinDecodingResponse decodeVin(String value) {
        Vin vin = new Vin(value);
        DecodedVehicle vehicle = online.decode(vin)
                .filter(DecodedVehicle::hasMake)
                .map(this::withCatalogMakeName)
                .or(() -> curated.makeOfWmi(vin.wmi()).map(DecodedVehicle::makeOnly))
                .orElseGet(() -> new DecodedVehicle(null, null, null, null, null, null, null, null, "NONE"));
        ModelYears years = offered();
        Integer year = Optional.ofNullable(vehicle.year()).filter(years::contains).orElse(null);
        boolean yearOutOfRange = Objects.nonNull(vehicle.year()) && vehicle.year() < years.from();
        return mapper.toResponse(vin, vehicle, year, yearOutOfRange);
    }

    /** vPIC writes makes in capitals ("VOLKSWAGEN"); show the catalog's spelling when it knows the make. */
    private DecodedVehicle withCatalogMakeName(DecodedVehicle decoded) {
        return curated.makes().stream()
                .filter(make -> NAMES.compare(make.name(), decoded.make()) == 0
                        || (make.inVpic() && NAMES.compare(make.vpicName(), decoded.make()) == 0))
                .findFirst()
                .map(make -> new DecodedVehicle(make.name(), decoded.model(), decoded.year(), decoded.bodyClass(),
                        decoded.fuelType(), decoded.transmission(), decoded.doors(), decoded.seats(),
                        decoded.source()))
                .orElse(decoded);
    }

    private CatalogMake findMake(String name) {
        return curated.makes().stream()
                .filter(make -> NAMES.compare(make.name(), Objects.requireNonNullElse(name, "")) == 0)
                .findFirst()
                .orElseThrow(() -> new BusinessRuleViolationException("Unknown make: " + name));
    }

    private ModelYears offered() {
        return ModelYears.offeredIn(Year.now(clock));
    }
}
