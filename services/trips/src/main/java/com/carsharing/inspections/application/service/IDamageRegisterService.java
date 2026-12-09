package com.carsharing.inspections.application.service;

import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.inspections.domain.model.InspectionId;
import java.util.List;

/**
 * Keeps a car's damage register up to date from completed inspections (Trip inspections' own listener). Every change
 * runs in its own transaction, one {@code CarDamage} at a time, and can run more than once.
 */
public interface IDamageRegisterService {

    /** The new damages of a completed inspection, by the ids they get in the register. */
    List<CarDamageId> newDamagesOf(InspectionId inspectionId);

    /** The known damages the renter confirmed are still there. */
    List<CarDamageId> stillThereOf(InspectionId inspectionId);

    /** Adds one new damage to the register, unless it is there already. */
    void register(InspectionId inspectionId, CarDamageId damageId);

    /** Records that the renter of this inspection saw a known damage again. */
    void seenAgain(InspectionId inspectionId, CarDamageId damageId);
}
