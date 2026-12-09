package com.carsharing.messaging.application.dto;

import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.messaging.domain.enums.TripStatus;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Messaging's translation of one of Booking's events (application input of {@code IBookingNewsService}).
 *
 * @param eventId         Booking's event id: the notice is posted once per event
 * @param renterFirstName known only on requests; a fallback name when Renters cannot be asked
 * @param detail          the decline reason or the cancelling party; {@code null} otherwise
 */
public record BookingNews(UUID eventId, UUID bookingId, UUID renterId, UUID hostId, NoticeKind kind,
                          TripStatus tripStatus, String carName, LocalDate startDate, LocalDate endDate,
                          String renterFirstName, String detail) {
}
