package com.carsharing.inspections.application.service.impl;

import com.carsharing.booking.TripInspections;
import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.TripInspection;
import com.carsharing.inspections.domain.repository.TripInspectionRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implements Booking's port {@link TripInspections} from the inspections table (dependency inversion: Booking asks,
 * without depending on Trip inspections). Read-only, one hop.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TripInspectionsImpl implements TripInspections {

    private final TripInspectionRepository inspections;

    @Override
    public boolean isCheckInCompleted(UUID bookingId) {
        return isCompleted(bookingId, InspectionStage.CHECK_IN);
    }

    @Override
    public boolean isCheckOutCompleted(UUID bookingId) {
        return isCompleted(bookingId, InspectionStage.CHECK_OUT);
    }

    private boolean isCompleted(UUID bookingId, InspectionStage stage) {
        return inspections.findByBookingIdAndStage(new BookingId(bookingId), stage)
                .map(TripInspection::isCompleted)
                .orElse(false);
    }
}
