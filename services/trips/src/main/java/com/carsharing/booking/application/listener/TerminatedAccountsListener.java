package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.ITerminatedAccountService;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.hosts.events.HostTerminated;
import com.carsharing.renters.events.RenterTerminated;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Our team terminated a renter's or a host's account: their open requests are declined and their confirmed trips
 * cancelled by our team, one booking per transaction. The renter gets everything back and any security deposit is let
 * go (Payments, on {@code BookingCancelled}); both sides are emailed (Notifications) and the trip chat gets a notice
 * (Messaging). Trips under way go on. A redelivered event finds nothing left to end.
 */
@Component("bookingTerminatedAccountsListener")
@RequiredArgsConstructor
public class TerminatedAccountsListener {

    private final ITerminatedAccountService terminatedAccounts;

    @ApplicationModuleListener
    void on(RenterTerminated event) {
        end(terminatedAccounts.openBookingsOfRenter(new RenterId(event.renterId())), event.decidedBy());
    }

    @ApplicationModuleListener
    void on(HostTerminated event) {
        end(terminatedAccounts.openBookingsOfHost(new HostId(event.hostId())), event.decidedBy());
    }

    private void end(List<BookingId> bookings, UUID staffId) {
        Instant now = Instant.now();
        bookings.forEach(id -> terminatedAccounts.endBecauseAccountTerminated(id, staffId, now));
    }
}
