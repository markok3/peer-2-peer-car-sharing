package com.carsharing.inspections.application.service;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.RepairDamageRequest;
import java.util.List;
import java.util.UUID;

/** Use cases of a car's damage register: what is known, the host's history, repairs. */
public interface ICarDamageService {

    /** The car's known (active) damage, newest first. Public: renters see it before they book. */
    List<CarDamageResponse> knownDamageOf(UUID listingId);

    /** The car's whole register, repaired damage included; only for the car's host. */
    List<CarDamageResponse> historyOf(UUID actor, UUID listingId);

    /** The car's host marks a damage as repaired; it stays in the register. */
    CarDamageResponse repair(UUID actor, UUID damageId, RepairDamageRequest request);
}
