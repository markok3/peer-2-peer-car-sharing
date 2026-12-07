package com.carsharing.support.application.dto;

import java.time.LocalDate;
import java.util.UUID;

/** The trip of a case: the copy from when it was opened, or (staff) as Booking reports it now. */
public record CaseTripResponse(UUID bookingId, String carName, LocalDate startDate, LocalDate endDate,
                               String status) {
}
