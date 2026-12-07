package com.carsharing.support.domain.model;

import com.carsharing.support.domain.enums.RequesterKind;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * A trip as Booking reports it now (not persisted; Support's translation of Booking's open host service). Decides
 * whose trip it is and whether it runs or starts soon.
 *
 * @param status Booking's status: {@code REQUESTED}, {@code CONFIRMED}, {@code IN_PROGRESS}, {@code COMPLETED},
 *               {@code CANCELLED}, {@code DECLINED} or {@code EXPIRED}
 */
public record Trip(UUID bookingId, UUID renterId, UUID hostId, String carName, LocalDate startDate,
                   LocalDate endDate, String status) {

    /** The trip is the requester's: they rent it or host it. */
    public boolean involves(Requester requester) {
        return requester.kind() == RequesterKind.RENTER
                ? requester.accountId().equals(renterId)
                : requester.accountId().equals(hostId);
    }

    /** The trip runs now, or it is confirmed and starts today or tomorrow. */
    public boolean isUnderWayOrStartingSoon(LocalDate today) {
        if ("IN_PROGRESS".equals(status)) {
            return true;
        }
        return "CONFIRMED".equals(status) && Objects.nonNull(startDate) && !startDate.isAfter(today.plusDays(1));
    }
}
