package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.StaffBookingResponse;
import com.carsharing.booking.application.dto.StaffBookingSearchResponse;
import com.carsharing.booking.application.dto.SupportCancelBookingRequest;
import com.carsharing.booking.domain.enums.BookingStatus;
import java.util.UUID;

/** Staff work with bookings (support v6): search, read any booking, cancel a trip. */
public interface IBookingStaffService {

    StaffBookingSearchResponse search(UUID bookingId, UUID renterId, UUID hostId, UUID listingId,
                                      BookingStatus status, int page, int size);

    StaffBookingResponse get(UUID bookingId);

    StaffBookingResponse cancel(UUID bookingId, UUID staffId, SupportCancelBookingRequest request);
}
