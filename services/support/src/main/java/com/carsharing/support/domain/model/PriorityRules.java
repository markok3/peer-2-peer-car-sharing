package com.carsharing.support.domain.model;

import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseTopic;
import java.time.LocalDate;
import java.util.Optional;

/**
 * How urgent a new case is, from its topic and its trip (the requester does not pick the priority):
 * <ul>
 *   <li>safety is always urgent;</li>
 *   <li>a trip problem while the trip runs, or on its pick-up day or the day before, is urgent; any other topic
 *       about such a trip is high;</li>
 *   <li>bookings, trips, payments, payouts, damage and accounts are normal; listings and the rest are low.</li>
 * </ul>
 */
public final class PriorityRules {

    private PriorityRules() {
    }

    public static CasePriority of(CaseTopic topic, Optional<Trip> trip, LocalDate today) {
        if (topic == CaseTopic.SAFETY) {
            return CasePriority.URGENT;
        }
        if (topic == CaseTopic.APPEAL) {
            return CasePriority.HIGH;
        }
        if (trip.filter(t -> t.isUnderWayOrStartingSoon(today)).isPresent()) {
            return topic == CaseTopic.TRIP_PROBLEM ? CasePriority.URGENT : CasePriority.HIGH;
        }
        return switch (topic) {
            case LISTING, OTHER -> CasePriority.LOW;
            default -> CasePriority.NORMAL;
        };
    }
}
