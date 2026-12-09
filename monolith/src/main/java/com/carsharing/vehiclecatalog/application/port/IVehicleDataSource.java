package com.carsharing.vehiclecatalog.application.port;

import com.carsharing.vehiclecatalog.domain.model.DecodedVehicle;
import com.carsharing.vehiclecatalog.domain.model.Vin;
import java.util.List;
import java.util.Optional;

/**
 * An online vehicle database (NHTSA vPIC today; a paid European decoder could implement it too).
 * Implementations never fail the caller: when the source is unreachable they answer with nothing.
 */
public interface IVehicleDataSource {

    /** Model names of the make (by the source's own make name) in that model year. */
    List<String> modelsOf(String sourceMakeName, int modelYear);

    Optional<DecodedVehicle> decode(Vin vin);
}
