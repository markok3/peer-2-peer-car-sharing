package com.carsharing.balances.application.service.impl;

import com.carsharing.balances.application.config.BalancesProperties;
import com.carsharing.balances.application.service.IHostEarningService;
import com.carsharing.balances.application.service.ILedgerService;
import com.carsharing.balances.domain.enums.EarningKind;
import com.carsharing.balances.domain.enums.EarningStatus;
import com.carsharing.balances.domain.model.BookingId;
import com.carsharing.balances.domain.model.FeePolicy;
import com.carsharing.balances.domain.model.GatewayReference;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.HostEarningId;
import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.JournalEntry;
import com.carsharing.balances.domain.repository.HostEarningRepository;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargePaid;
import com.carsharing.payments.events.MileageChargeDisputed;
import com.carsharing.payments.events.MileageChargePaid;
import com.carsharing.payments.events.MileageChargeRefunded;
import com.carsharing.payments.events.MileageDisputeDecided;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositCaptured;
import com.carsharing.payments.events.SecurityDepositRefunded;
import com.carsharing.payments.events.TripPaymentCaptured;
import com.carsharing.payments.events.TripPaymentDisputeClosed;
import com.carsharing.payments.events.TripPaymentDisputed;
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

    /** Payments' refund reason for goodwill from our support team (support v6). */
    private static final String GOODWILL = "GOODWILL";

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
                earning.getGrossMinor(), earning.getFeeMinor(), earning.getCurrency(), event.chargeReference(),
                event.capturedAt()));
    }

    @Override
    @Transactional
    public void claimPaid(ClaimChargePaid event) {
        if (event.coveredByPlatform()) {
            claimRecovered(event);
            return;
        }
        if (event.amountMinor() <= 0) {
            // The renter's security deposit paid all of it (security deposit v1): booked from SecurityDepositApplied.
            return;
        }
        if (earnings.findByClaimIdAndKind(event.claimId(), EarningKind.CLAIM).isPresent()) {
            return;
        }
        HostId host = new HostId(event.hostId());
        BookingId booking = new BookingId(event.bookingId());
        HostEarning earning = HostEarning.recordClaim(HostEarningId.newId(), host, booking, event.claimId(),
                event.carName(), event.amountMinor(), event.currency(), event.paidAt(),
                Objects.isNull(event.chargeReference()) ? null : new GatewayReference(event.chargeReference()),
                properties.releaseAfter());
        earnings.save(earning);
        ledger.record(JournalEntry.claimPaid(host, booking, event.claimId(), earning.getId().value(),
                earning.getGrossMinor(), earning.getCurrency(), event.chargeReference(), event.paidAt()));
    }

    /** Claims v3: the host was paid from the protection fund already; the renter's money goes back to the fund. */
    private void claimRecovered(ClaimChargePaid event) {
        if (ledger.isRecorded("claim-recovered:" + event.claimId())) {
            return;
        }
        // Not there yet: the cover is still being booked. Failing lets the event be delivered again.
        HostEarning earning = earnings.findByClaimIdAndKind(event.claimId(), EarningKind.CLAIM).orElseThrow(() ->
                new IllegalStateException("Claim " + event.claimId() + " was covered but its earning isn't booked yet"));
        ledger.record(JournalEntry.claimRecovered(earning.getHostId(), earning.getBookingId(), event.claimId(),
                earning.getId().value(), event.amountMinor(), event.currency(), event.chargeReference(),
                event.paidAt()));
    }

    @Override
    @Transactional
    public void claimCovered(ClaimChargeCoveredByPlatform event) {
        if (earnings.findByClaimIdAndKind(event.claimId(), EarningKind.CLAIM).isPresent()) {
            return;
        }
        HostId host = new HostId(event.hostId());
        BookingId booking = new BookingId(event.bookingId());
        HostEarning earning = HostEarning.recordClaim(HostEarningId.newId(), host, booking, event.claimId(),
                event.carName(), event.amountMinor(), event.currency(), event.coveredAt(), null,
                properties.releaseAfter());
        earnings.save(earning);
        ledger.record(JournalEntry.claimCovered(host, booking, event.claimId(), earning.getId().value(),
                earning.getGrossMinor(), earning.getCurrency(), event.coveredAt()));
    }

    @Override
    @Transactional
    public void depositCaptured(SecurityDepositCaptured event) {
        BookingId booking = new BookingId(event.bookingId());
        if (ledger.isRecorded("deposit-captured:" + booking.value())) {
            return;
        }
        ledger.record(JournalEntry.depositCaptured(new HostId(event.hostId()), booking, event.amountMinor(),
                event.currency(), event.chargeReference(), event.capturedAt()));
    }

    @Override
    @Transactional
    public void depositApplied(SecurityDepositApplied event) {
        if (earnings.findByClaimIdAndKind(event.claimId(), EarningKind.DEPOSIT).isPresent()) {
            return;
        }
        HostId host = new HostId(event.hostId());
        BookingId booking = new BookingId(event.bookingId());
        HostEarning earning = HostEarning.recordDeposit(HostEarningId.newId(), host, booking, event.claimId(),
                event.carName(), event.appliedMinor(), event.currency(), event.appliedAt(),
                Objects.isNull(event.chargeReference()) ? null : new GatewayReference(event.chargeReference()),
                properties.releaseAfter());
        earnings.save(earning);
        ledger.record(JournalEntry.depositApplied(host, booking, earning.getId().value(), earning.getGrossMinor(),
                earning.getCurrency(), event.appliedAt()));
    }

    @Override
    @Transactional
    public void depositRefunded(SecurityDepositRefunded event) {
        BookingId booking = new BookingId(event.bookingId());
        if (ledger.isRecorded("deposit-refunded:" + booking.value())) {
            return;
        }
        ledger.record(JournalEntry.depositRefunded(new HostId(event.hostId()), booking, event.amountMinor(),
                event.currency(), event.refundReference(), event.refundedAt()));
    }

    @Override
    @Transactional
    public void tripRefunded(TripPaymentRefunded event) {
        if (GOODWILL.equals(event.reason())) {
            goodwillRefunded(event);
            return;
        }
        if (ledger.isRecorded("trip-refunded:" + event.refundId())) {
            return;
        }
        // Not there yet: the charge is still being booked. Failing lets the event be delivered again.
        HostEarning earning = earnings.findByTripPaymentId(event.tripPaymentId()).orElseThrow(() ->
                new IllegalStateException("No earning yet for trip payment " + event.tripPaymentId()));
        long left = earning.getGrossMinor() - earning.getRefundedGrossMinor();
        if (event.refundedTotalMinor() >= event.chargedMinor() && left > event.amountMinor()) {
            // Everything is back with the renter, part of it as goodwill (support v6): the trip earned nothing.
            HostEarning.RefundShare share = earning.refund(left);
            earnings.save(earning);
            ledger.record(JournalEntry.tripRefundedAfterGoodwill(earning.getHostId(), earning.getBookingId(),
                    event.tripPaymentId(), event.refundId(), earning.getId().value(), share.feePart(),
                    share.netPart(), share.fromAvailable(), event.amountMinor(), earning.getCurrency(),
                    event.refundReference(), event.refundedAt()));
            return;
        }
        HostEarning.RefundShare share = earning.refund(event.amountMinor());
        earnings.save(earning);
        ledger.record(JournalEntry.tripRefunded(earning.getHostId(), earning.getBookingId(), event.tripPaymentId(),
                event.refundId(), earning.getId().value(), share.feePart(), share.netPart(), share.fromAvailable(),
                earning.getCurrency(), event.refundReference(), event.refundedAt()));
    }

    /** Goodwill (support v6) is the platform's: booked against its losses, the host's earning stays as it is. */
    private void goodwillRefunded(TripPaymentRefunded event) {
        if (ledger.isRecorded("goodwill-refunded:" + event.refundId())) {
            return;
        }
        ledger.record(JournalEntry.goodwillRefunded(new HostId(event.hostId()), new BookingId(event.bookingId()),
                event.tripPaymentId(), event.refundId(), event.amountMinor(), event.currency(),
                event.refundReference(), event.refundedAt()));
    }

    @Override
    @Transactional
    public void mileagePaid(MileageChargePaid event) {
        BookingId booking = new BookingId(event.bookingId());
        if (earnings.findByBookingIdAndKind(booking, EarningKind.MILEAGE).isPresent()) {
            return;
        }
        HostId host = new HostId(event.hostId());
        HostEarning earning = HostEarning.recordMileage(HostEarningId.newId(), host, booking, event.carName(),
                event.amountMinor(), event.currency(), FeePolicy.CURRENT, event.paidAt(),
                Objects.isNull(event.chargeReference()) ? null : new GatewayReference(event.chargeReference()),
                properties.releaseAfter());
        earnings.save(earning);
        ledger.record(JournalEntry.mileageCharged(host, booking, earning.getId().value(), earning.getGrossMinor(),
                earning.getFeeMinor(), earning.getCurrency(), event.chargeReference(), event.paidAt()));
    }

    @Override
    @Transactional
    public void mileageRefunded(MileageChargeRefunded event) {
        BookingId booking = new BookingId(event.bookingId());
        if (ledger.isRecorded("mileage-refunded:" + booking.value())) {
            return;
        }
        HostEarning earning = mileageEarningOf(booking);
        HostEarning.RefundShare share = earning.refund(event.amountMinor());
        earnings.save(earning);
        ledger.record(JournalEntry.mileageRefunded(earning.getHostId(), booking, earning.getId().value(),
                share.feePart(), share.netPart(), share.fromAvailable(), earning.getCurrency(),
                event.refundReference(), event.refundedAt()));
    }

    @Override
    @Transactional
    public void mileageDisputed(MileageChargeDisputed event) {
        if (!event.paid()) {
            return;
        }
        HostEarning earning = mileageEarningOf(new BookingId(event.bookingId()));
        earning.holdForReview();
        earnings.save(earning);
    }

    @Override
    @Transactional
    public void mileageDisputeDecided(MileageDisputeDecided event) {
        earnings.findByBookingIdAndKind(new BookingId(event.bookingId()), EarningKind.MILEAGE).ifPresent(earning -> {
            earning.reviewEnded();
            earnings.save(earning);
        });
    }

    /** The mileage earning; not there yet while the charge is still being booked (failing redelivers the event). */
    private HostEarning mileageEarningOf(BookingId booking) {
        return earnings.findByBookingIdAndKind(booking, EarningKind.MILEAGE).orElseThrow(() ->
                new IllegalStateException("No mileage earning yet for booking " + booking.value()));
    }

    @Override
    @Transactional
    public void disputeOpened(TripPaymentDisputed event) {
        if (ledger.isRecorded("dispute-opened:" + event.disputeId())) {
            return;
        }
        HostEarning earning = earningOf(event.tripPaymentId());
        earning.disputeOpened();
        earnings.save(earning);
        ledger.record(JournalEntry.disputeOpened(earning.getHostId(), earning.getBookingId(), event.tripPaymentId(),
                event.disputeId(), earning.getId().value(), event.amountMinor(), event.currency(),
                event.disputeReference(), event.openedAt()));
        log.warn("Payouts of host {} stop: trip payment {} is disputed ({})", earning.getHostId(),
                event.tripPaymentId(), event.reason());
    }

    @Override
    @Transactional
    public void disputeClosed(TripPaymentDisputeClosed event) {
        String key = (event.lost() ? "dispute-lost:" : "dispute-won:") + event.disputeId();
        if (ledger.isRecorded(key)) {
            return;
        }
        // Opened first (events may arrive out of order: failing lets this one be delivered again).
        if (!ledger.isRecorded("dispute-opened:" + event.disputeId())) {
            throw new IllegalStateException("Dispute " + event.disputeId() + " closed before it was booked as opened");
        }
        HostEarning earning = earningOf(event.tripPaymentId());
        if (event.lost()) {
            earning.disputeLost();
            earnings.save(earning);
            ledger.record(JournalEntry.disputeLost(earning.getHostId(), earning.getBookingId(), event.tripPaymentId(),
                    event.disputeId(), earning.getId().value(), event.amountMinor(), event.currency(),
                    event.disputeReference(), event.closedAt()));
            log.warn("Dispute {} of trip payment {} lost: {} {} is the platform's loss", event.disputeId(),
                    event.tripPaymentId(), event.amountMinor(), event.currency());
        } else {
            earning.disputeWon();
            earnings.save(earning);
            ledger.record(JournalEntry.disputeWon(earning.getHostId(), earning.getBookingId(), event.tripPaymentId(),
                    event.disputeId(), earning.getId().value(), event.amountMinor(), event.currency(),
                    event.disputeReference(), event.closedAt()));
        }
    }

    /** The trip's earning; not there yet while the charge is still being booked (failing redelivers the event). */
    private HostEarning earningOf(UUID tripPaymentId) {
        return earnings.findByTripPaymentId(tripPaymentId).orElseThrow(() ->
                new IllegalStateException("No earning yet for trip payment " + tripPaymentId));
    }

    @Override
    @Transactional
    public void bookingSettled(UUID bookingId, Instant at) {
        earnings.findByBookingIdAndKind(new BookingId(bookingId), EarningKind.TRIP).ifPresent(earning -> {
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
