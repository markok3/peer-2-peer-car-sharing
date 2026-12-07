package com.carsharing.inspections.domain.exception;

import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.shared.domain.NotFoundException;

/** The renter has not opened this inspection of the trip yet. */
public class TripInspectionNotFoundException extends NotFoundException {

    public TripInspectionNotFoundException(BookingId bookingId, InspectionStage stage) {
        super("Inspection", "%s of trip %s".formatted(stage.name().toLowerCase().replace('_', '-'), bookingId));
    }
}
