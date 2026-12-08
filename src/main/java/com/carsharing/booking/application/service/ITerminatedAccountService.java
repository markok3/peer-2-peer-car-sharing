package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Ends the bookings that can't go ahead once our team terminated a renter's or a host's account: open requests are
 * declined and confirmed trips cancelled by our team, everything back to the renter. Each booking is changed in its own
 * transaction (one aggregate per transaction); everything is idempotent.
 */
public interface ITerminatedAccountService {

    /** The renter's open requests and confirmed trips. */
    List<BookingId> openBookingsOfRenter(RenterId renterId);

    /** The host's open requests and confirmed trips, on all their cars. */
    List<BookingId> openBookingsOfHost(HostId hostId);

    /** Ends one booking because an account of its trip was terminated, if it is still open. */
    void endBecauseAccountTerminated(BookingId id, UUID staffId, Instant now);
}
