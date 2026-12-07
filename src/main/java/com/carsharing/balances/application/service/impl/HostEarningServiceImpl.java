package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.config.BalancesProperties;
import com.carsharing.balances.application.service.IHostEarningService;
import com.carsharing.balances.application.service.ILedgerService;
import com.carsharing.balances.domain.enums.EarningStatus;
import com.carsharing.balances.domain.model.BookingId;
import com.carsharing.balances.domain.model.FeePolicy;
import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.HostEarningId;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.repository.HostEarningRepository;
import com.carsharing.payments.events.TripPaymentCaptured;
import com.carsharing.payments.events.TripPaymentRefunded;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Thin: loads the earning, lets it decide, saves it and books the matching ledger entry in the same transaction.
 * Repeated events change nothing (one earning per trip payment, one entry per idempotency key).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HostEarningServiceImpl implements IHostEarningService {

    private final HostEarningRepository earnings;
    private final ILedgerService ledger;
    private final BalancesProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void tripCharged(TripPaymentCaptured event) {
        if (Objects.isNull(event.bookingId())) {
            log.warn("Trip payment {} was charged without a booking; no earning recorded", event.tripPaymentId());
            return;
        }
        if (earnings.findByTripPaymentId(event.tripPaymentId()).isPresent()) {
            return;
        }
        HostId host = new HostId(event.hostId());
        BookingId booking = new BookingId(event.bookingId());
        HostEarning earning = HostEarning.record(HostEarningId.newId(), host, booking, event.tripPaymentId(),
                event.listingId(), event.carName(), event.startDate(), event.endDate(), event.amountMinor(),
                event.currency(), FeePolicy.CURRENT, event.capturedAt(),
                Objects.isNull(event.chargeReference()) ? null : new GatewayReference(event.chargeReference()));
        earnings.save(earning);
        ledger.record(JournalEntry.tripCharged(host, booking, event.tripPaymentId(), earning.getId().value(),
                earning.getGrossMinor(), earning.getFeeMinor(), earning.getCurrency(), event.capturedAt()));
    }

    @Override
    @Transactional
    public void tripRefunded(TripPaymentRefunded event) {
        if (ledger.isRecorded("trip-refunded:" + event.refundId())) {
            return;
        }
        // Not there yet: the charge is still being booked. Failing lets the event be delivered again.
        HostEarning earning = earnings.findByTripPaymentId(event.tripPaymentId()).orElseThrow(() ->
                new IllegalStateException("No earning yet for trip payment " + event.tripPaymentId()));
        HostEarning.RefundShare share = earning.refund(event.amountMinor());
        earnings.save(earning);
        ledger.record(JournalEntry.tripRefunded(earning.getHostId(), earning.getBookingId(), event.tripPaymentId(),
                event.refundId(), earning.getId().value(), share.feePart(), share.netPart(), share.fromAvailable(),
                earning.getCurrency(), event.refundedAt()));
    }

    @Override
    @Transactional
    public void bookingSettled(UUID bookingId, Instant at) {
        earnings.findByBookingId(new BookingId(bookingId)).ifPresent(earning -> {
            earning.settle(at, properties.releaseAfter());
            earnings.save(earning);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<HostEarningId> dueForRelease() {
        return earnings.findDue(EarningStatus.IN_DISPUTE_WINDOW, clock.instant());
    }

    @Override
    @Transactional
    public void release(HostEarningId id) {
        Instant now = clock.instant();
        earnings.findById(id).filter(earning -> earning.isDueForRelease(now)).ifPresent(earning -> {
            long released = earning.release(now);
            earnings.save(earning);
            if (released > 0) {
                ledger.record(JournalEntry.earningReleased(earning.getHostId(), earning.getBookingId(),
                        earning.getId().value(), released, earning.getCurrency(), now));
            }
        });
    }
}
