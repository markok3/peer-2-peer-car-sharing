package com.carsharing.inspections.application.listener;

import com.carsharing.inspections.application.service.IDamageRegisterService;
import com.carsharing.inspections.domain.model.InspectionId;
import com.carsharing.inspections.events.TripInspectionCompleted;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Trip inspections' own reaction to a completed inspection: its new damage enters the car's damage register, and the
 * known damage the renter ticked is recorded as seen again. Each damage in its own transaction.
 */
@Component
@RequiredArgsConstructor
public class DamageRegisterListener {

    private final IDamageRegisterService register;

    @ApplicationModuleListener
    void on(TripInspectionCompleted event) {
        if (Objects.isNull(event.listingId())) {
            return;
        }
        InspectionId inspectionId = new InspectionId(event.inspectionId());
        register.newDamagesOf(inspectionId).forEach(damageId -> register.register(inspectionId, damageId));
        register.stillThereOf(inspectionId).forEach(damageId -> register.seenAgain(inspectionId, damageId));
    }
}
