package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.application.service.IDamageRegisterService;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.inspections.domain.model.InspectionId;
import com.carsharing.inspections.domain.model.TripInspection;
import com.carsharing.inspections.domain.repository.CarDamageRepository;
import com.carsharing.inspections.domain.repository.TripInspectionRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills a car's damage register from completed inspections, one {@link CarDamage} per transaction
 * ({@code REQUIRES_NEW}), so every change stays one aggregate per transaction and a failure retries only its damage.
 * Idempotent: a damage already in the register is not added again; a confirmation counts once per inspection.
 */
@Service
@RequiredArgsConstructor
public class DamageRegisterServiceImpl implements IDamageRegisterService {

    private final TripInspectionRepository inspections;
    private final CarDamageRepository carDamages;

    @Override
    @Transactional(readOnly = true)
    public List<CarDamageId> newDamagesOf(InspectionId inspectionId) {
        return completed(inspectionId).getNewDamages().stream()
                .map(damage -> new CarDamageId(damage.damageId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CarDamageId> stillThereOf(InspectionId inspectionId) {
        return completed(inspectionId).getStillThereDamageIds().stream().map(CarDamageId::new).toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void register(InspectionId inspectionId, CarDamageId damageId) {
        if (carDamages.existsById(damageId)) {
            return;
        }
        TripInspection inspection = completed(inspectionId);
        inspection.getNewDamages().stream()
                .filter(damage -> damage.damageId().equals(damageId.value()))
                .findFirst()
                .ifPresent(damage -> carDamages.save(CarDamage.reported(inspection, damage)));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void seenAgain(InspectionId inspectionId, CarDamageId damageId) {
        TripInspection inspection = completed(inspectionId);
        carDamages.findById(damageId).ifPresent(damage -> {
            damage.seenAgain(inspectionId, inspection.getCompletedAt());
            carDamages.save(damage);
        });
    }

    private TripInspection completed(InspectionId inspectionId) {
        return inspections.findById(inspectionId)
                .filter(TripInspection::isCompleted)
                .orElseThrow(() -> new IllegalStateException("Inspection %s is not completed".formatted(inspectionId)));
    }
}
