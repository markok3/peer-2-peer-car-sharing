package com.carsharing.payments.application.service.impl;

import com.carsharing.booking.events.TripMileage;
import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.dto.DecideMileageDisputeRequest;
import com.carsharing.payments.application.dto.DisputeMileageRequest;
import com.carsharing.payments.application.dto.MileageChargeResponse;
import com.carsharing.payments.application.dto.PayMileageRequest;
import com.carsharing.payments.application.dto.StaffMileageChargeResponse;
import com.carsharing.payments.application.enums.HoldStatus;
import com.carsharing.payments.application.enums.RefundOutcome;
import com.carsharing.payments.application.mapper.MileageChargeDtoMapper;
import com.carsharing.payments.application.port.HoldResult;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.port.RefundResult;
import com.carsharing.payments.application.service.IMileageChargeService;
import com.carsharing.payments.domain.enums.MileageChargeStatus;
import com.carsharing.payments.domain.enums.MileageDisputeStatus;
import com.carsharing.payments.domain.enums.MileageRefundStatus;
import com.carsharing.payments.domain.exception.MileageChargeNotFoundException;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.MileageCharge;
import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.payments.domain.model.PaymentProfile;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SavedCard;
import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.repository.MileageChargeRepository;
import com.carsharing.payments.domain.repository.PaymentProfileRepository;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mileage charges, like claim charges: the attempt is stored first, the provider is asked outside any transaction,
 * and its answer is stored (retried when a webhook changed the charge in between). Nothing the browser says about a
 * payment is trusted: the answer is always read from the provider. A decided refund is stored first and sent the same
 * way.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class MileageChargeServiceImpl implements IMileageChargeService {

    private static final Logger log = LoggerFactory.getLogger(MileageChargeServiceImpl.class);
    private static final int ATTEMPTS = 3;

    private final MileageChargeRepository charges;
    private final PaymentProfileRepository profiles;
    private final TripPaymentRepository tripPayments;
    private final IPaymentGateway gateway;
    private final MileageChargeDtoMapper mapper;
    private final PaymentsProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;

    /** What the provider needs to charge, read in the first transaction. */
    private record Attempt(String key, GatewayReference payer, GatewayReference card, Amount amount,
                           boolean offSession, Optional<GatewayReference> toCancel) {
    }

    // --- Opening and the automatic charge ----------------------------------------------------------------------------

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void tripEnded(UUID bookingId, UUID renterId, UUID hostId, String carName, TripMileage mileage) {
        if (Objects.isNull(mileage) || Objects.isNull(mileage.extraCharge()) || !mileage.extraCharge().isPositive()
                || Objects.isNull(mileage.extraKmFee()) || Objects.isNull(mileage.includedKm())) {
            return;
        }
        MileageChargeId id = mapper.toMileageChargeId(bookingId);
        Optional<Attempt> automatic = Objects.requireNonNull(inTransaction(() ->
                openOrResume(id, renterId, hostId, carName, mileage)));
        automatic.ifPresent(attempt -> send(id, attempt));
    }

    /** Opens the charge (once) and starts the automatic attempt when allowed; or resumes one never answered. */
    private Optional<Attempt> openOrResume(MileageChargeId id, UUID renterId, UUID hostId, String carName,
                                           TripMileage mileage) {
        Optional<MileageCharge> existing = charges.findById(id);
        if (existing.isPresent()) {
            MileageCharge charge = existing.get();
            if (charge.isInterrupted() && charge.isLastAttemptAutomatic()) {
                // The automatic charge's answer never came back: send it again as it was (same key, same card).
                return profiles.findById(charge.getRenterId()).map(profile -> new Attempt(charge.attemptKey(),
                        profile.getPayer(), profile.card(charge.getCardId()).getGatewayReference(),
                        charge.amountDue(), true, Optional.empty()));
            }
            return Optional.empty();
        }
        Amount amount = Amount.of(mileage.extraCharge().amount(), mileage.extraCharge().currency());
        if (!amount.currency().equals(properties.settlementCurrency())) {
            log.error("Extra kilometres of trip {} are in {}, but payments are only taken in {}; support settles it",
                    id, amount.currency(), properties.settlementCurrency());
            return Optional.empty();
        }
        Amount feePerKm = Amount.of(mileage.extraKmFee().amount(), mileage.extraKmFee().currency());
        RenterId renter = new RenterId(renterId);
        Optional<TripPayment> trip = tripPayments.findByBookingId(new BookingId(id.value()))
                .filter(payment -> payment.getRenterId().equals(renter));
        boolean autoChargeAllowed = trip.map(TripPayment::allowsAutomaticMileageCharges).orElse(false);
        SavedCardId tripCard = trip.map(TripPayment::getCardId).orElse(null);
        MileageCharge charge = MileageCharge.open(id, renter, new HostId(hostId), carName,
                mileage.pickUpOdometerKm(), mileage.returnOdometerKm(), mileage.includedKm(), mileage.extraKm(),
                feePerKm, amount, autoChargeAllowed, tripCard, clock.instant(),
                properties.mileage().disputeWindow());
        log.info("Trip {} went {} km over its allowance: renter {} owes {} (automatic charge allowed: {})", id,
                mileage.extraKm(), renterId, amount, autoChargeAllowed);
        Optional<Attempt> attempt = Optional.empty();
        if (charge.isDueForAutomaticCharge()) {
            Optional<PaymentProfile> profile = profiles.findById(renter);
            Optional<SavedCard> card = profile.flatMap(found ->
                    found.cardForAutomaticCharge(tripCard, YearMonth.now(clock)));
            if (card.isPresent()) {
                charge.startAutomaticAttempt(card.get());
                attempt = Optional.of(new Attempt(charge.attemptKey(), profile.get().getPayer(),
                        card.get().getGatewayReference(), charge.amountDue(), true, Optional.empty()));
            } else {
                log.info("Trip {}: the renter has no card to charge automatically; they pay on the trip's page", id);
                charge.noCardForAutomaticCharge();
            }
        }
        charges.save(charge);
        return attempt;
    }

    // --- Reading ----------------------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @Override
    public Optional<MileageChargeResponse> forTrip(UUID actor, UUID bookingId) {
        return charges.findById(mapper.toMileageChargeId(bookingId)).map(charge -> {
            charge.ensureVisibleTo(actor);
            return mapper.toResponse(charge, clock.instant());
        });
    }

    @Transactional(readOnly = true)
    @Override
    public List<MileageChargeResponse> listOwed(UUID renter) {
        return mapper.toResponses(charges.findByRenterIdOrderByOpenedAtDesc(new RenterId(renter)), clock.instant());
    }

    @Transactional(readOnly = true)
    @Override
    public List<MileageChargeResponse> listHosted(UUID host) {
        return mapper.toResponses(charges.findByHostIdOrderByOpenedAtDesc(new HostId(host)), clock.instant());
    }

    // --- The renter pays --------------------------------------------------------------------------------------------

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public MileageChargeResponse pay(UUID renter, UUID bookingId, PayMileageRequest request) {
        MileageChargeId id = mapper.toMileageChargeId(bookingId);
        Attempt attempt = Objects.requireNonNull(inTransaction(() -> start(renter, id, request)));
        return send(id, attempt);
    }

    private Attempt start(UUID actor, MileageChargeId id, PayMileageRequest request) {
        RenterId renter = new RenterId(actor);
        MileageCharge charge = load(id);
        charge.ensureOwedBy(renter);
        PaymentProfile profile = profiles.findById(renter)
                .orElseThrow(() -> new BusinessRuleViolationException("Add a card first"));
        if (charge.isInterrupted()) {
            // The provider never answered the last attempt: send the same attempt again (same key, same card).
            return new Attempt(charge.attemptKey(), profile.getPayer(),
                    profile.card(charge.getCardId()).getGatewayReference(), charge.amountDue(),
                    charge.isLastAttemptAutomatic(), Optional.empty());
        }
        SavedCard card = profile.cardToPayWith(new SavedCardId(request.paymentMethodId()), YearMonth.now(clock));
        Optional<GatewayReference> toCancel = charge.startAttempt(renter, card);
        charges.save(charge);
        return new Attempt(charge.attemptKey(), profile.getPayer(), card.getGatewayReference(), charge.amountDue(),
                false, toCancel);
    }

    /** Sends an attempt (an unfinished 3-D Secure one is cancelled first) and stores the provider's answer. */
    private MileageChargeResponse send(MileageChargeId id, Attempt attempt) {
        if (attempt.toCancel().isPresent()) {
            HoldResult cancelled = gateway.cancelClaimCharge(attempt.key(), attempt.toCancel().get());
            if (cancelled.status() == HoldStatus.CAPTURED) {
                log.info("Mileage charge {}: the earlier attempt was paid after all", id);
                return respond(applyResult(id, cancelled, attempt.amount()), null);
            }
        }
        HoldResult result = gateway.chargeMileage(id, attempt.key(), attempt.payer(), attempt.card(),
                attempt.amount(), attempt.offSession());
        log.info("Mileage charge {} ({}, {}): {}", id, attempt.key(), attempt.offSession() ? "automatic" : "renter",
                result.status());
        return respond(applyResult(id, result, attempt.amount()), result.clientToken());
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public MileageChargeResponse confirm(UUID renter, UUID bookingId) {
        MileageChargeId id = mapper.toMileageChargeId(bookingId);
        MileageCharge charge = Objects.requireNonNull(inTransaction(() -> {
            MileageCharge found = load(id);
            found.ensureOwedBy(new RenterId(renter));
            return found;
        }));
        if (Objects.isNull(charge.getIntent()) || charge.isSettled() || charge.getStatus() == MileageChargeStatus.DUE) {
            return respond(charge, null);
        }
        HoldResult result = gateway.readHold(charge.getIntent());
        return respond(applyResult(id, result, charge.amountDue()), result.clientToken());
    }

    // --- Dispute ----------------------------------------------------------------------------------------------------

    @Override
    public MileageChargeResponse dispute(UUID renter, UUID bookingId, DisputeMileageRequest request) {
        MileageCharge charge = load(mapper.toMileageChargeId(bookingId));
        charge.dispute(new RenterId(renter), request.reason(), clock.instant());
        log.info("Renter {} disputes the extra kilometres of trip {}", renter, bookingId);
        return respond(charges.save(charge), null);
    }

    @Transactional(readOnly = true)
    @Override
    public StaffMileageChargeResponse staffGet(UUID bookingId) {
        return mapper.toStaffResponse(load(mapper.toMileageChargeId(bookingId)), clock.instant());
    }

    @Transactional(readOnly = true)
    @Override
    public List<StaffMileageChargeResponse> openDisputes() {
        return charges.findByDisputeStatusOrderByDisputedAtAsc(MileageDisputeStatus.OPEN).stream()
                .map(charge -> mapper.toStaffResponse(charge, clock.instant())).toList();
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public StaffMileageChargeResponse decide(UUID staffId, UUID bookingId, DecideMileageDisputeRequest request) {
        MileageChargeId id = mapper.toMileageChargeId(bookingId);
        MileageCharge decided = Objects.requireNonNull(inTransaction(() -> {
            MileageCharge charge = load(id);
            charge.decide(staffId, Amount.of(request.owedAmount(), charge.getCurrency()), request.note(),
                    clock.instant());
            log.info("Staff {} decided the mileage dispute of trip {}: {} (refund {})", staffId, id,
                    charge.getDisputeStatus(), charge.getRefundMinor());
            return charges.save(charge);
        }));
        if (decided.refundToSend().isPresent()) {
            sendRefund(id);
        }
        return staffGet(bookingId);
    }

    /** Sends the decided refund outside any transaction and stores the answer. */
    private void sendRefund(MileageChargeId id) {
        MileageCharge charge = Objects.requireNonNull(inTransaction(() -> load(id)));
        Optional<Amount> toSend = charge.refundToSend();
        if (toSend.isEmpty() || Objects.isNull(charge.getIntent())) {
            return;
        }
        RefundResult result = gateway.refundMileage(charge.refundKey(), charge.getIntent(), toSend.get());
        log.info("Refund of mileage charge {} ({}): {}", id, toSend.get(), result.outcome());
        applyRefund(id, result);
    }

    // --- Provider answers ------------------------------------------------------------------------------------------

    @Override
    public boolean refreshFromProvider(String intentReference) {
        Optional<MileageCharge> found = charges.findByIntent(new GatewayReference(intentReference));
        if (found.isEmpty()) {
            return false;
        }
        MileageCharge charge = found.get();
        apply(charge, gateway.readHold(charge.getIntent()), charge.amountDue());
        charges.save(charge);
        return true;
    }

    @Override
    public boolean refreshRefundFromProvider(String refundReference) {
        Optional<MileageCharge> found = charges.findByRefund(new GatewayReference(refundReference));
        if (found.isEmpty()) {
            return false;
        }
        MileageCharge charge = found.get();
        applyRefund(charge, gateway.readRefund(charge.getRefund()));
        charges.save(charge);
        return true;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void finishPendingRefunds() {
        List<MileageChargeId> pending = Objects.requireNonNull(inTransaction(() ->
                charges.findByRefundStatus(MileageRefundStatus.PENDING).stream().map(MileageCharge::getId).toList()));
        for (MileageChargeId id : pending) {
            try {
                MileageCharge charge = Objects.requireNonNull(inTransaction(() -> load(id)));
                if (charge.refundToSend().isPresent()) {
                    sendRefund(id);
                } else if (Objects.nonNull(charge.getRefund())) {
                    applyRefund(id, gateway.readRefund(charge.getRefund()));
                }
            } catch (RuntimeException ex) {
                log.warn("Refund of mileage charge {} is still pending: {}", id, ex.getMessage());
            }
        }
    }

    private MileageCharge applyResult(MileageChargeId id, HoldResult result, Amount sent) {
        return withRetry(() -> {
            MileageCharge charge = load(id);
            apply(charge, result, sent);
            return charges.save(charge);
        });
    }

    private void apply(MileageCharge charge, HoldResult result, Amount sent) {
        switch (result.status()) {
            case ACTION_REQUIRED -> charge.actionRequired(result.hold());
            case PROCESSING, AUTHORIZED -> charge.processing(result.hold());
            case CAPTURED -> charge.paid(result.hold(), result.charge(), sent.minor(), clock.instant());
            case CANCELED -> charge.failed(result.hold(), "The payment was cancelled. You can pay again.");
            case FAILED -> charge.failed(result.hold(), result.failureReason());
        }
    }

    private void applyRefund(MileageChargeId id, RefundResult result) {
        withRetry(() -> {
            MileageCharge charge = load(id);
            applyRefund(charge, result);
            return charges.save(charge);
        });
    }

    private void applyRefund(MileageCharge charge, RefundResult result) {
        charge.refundSent(result.refund(), result.outcome() == RefundOutcome.SUCCEEDED,
                result.outcome() == RefundOutcome.FAILED, result.failureReason(), clock.instant());
    }

    private MileageChargeResponse respond(MileageCharge charge, String clientToken) {
        return mapper.toResponse(charge, clock.instant()).withClientToken(clientToken);
    }

    private MileageCharge load(MileageChargeId id) {
        return charges.findById(id).orElseThrow(() -> new MileageChargeNotFoundException(id));
    }

    private MileageCharge withRetry(Supplier<MileageCharge> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return Objects.requireNonNull(transactions.execute(status -> work.get()));
            } catch (ObjectOptimisticLockingFailureException concurrent) {
                if (attempt >= ATTEMPTS) {
                    throw concurrent;
                }
            }
        }
    }

    private <T> T inTransaction(Supplier<T> work) {
        return transactions.execute(status -> work.get());
    }
}
