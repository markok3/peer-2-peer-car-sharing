package com.carsharing.booking.application.dto;

import java.util.List;

/** A page of the staff booking search, latest pick-up day first (support v6). */
public record StaffBookingSearchResponse(List<BookingResponse> items, int page, int size, long totalItems,
                                         int totalPages) {
}
