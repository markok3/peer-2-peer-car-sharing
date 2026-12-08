package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.dto.ClaimChargeResponse;
import com.carsharing.payments.application.dto.PayClaimRequest;
import com.carsharing.payments.application.mapper.ClaimChargeDtoMapper;
import com.carsharing.payments.application.enums.HoldStatus;
import com.carsharing.payments.application.port.HoldResult;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.service.IClaimChargeService;
import com.carsharing.payments.domain.enums.ClaimChargeStatus;
import com.carsharing.payments.domain.exception.ClaimChargeNotFoundException;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.domain.model.ClaimCharge;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.PaymentProfile;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SavedCard;
import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.payments.domain.repository.ClaimChargeRepository;
import com.carsharing.payments.domain.repository.PaymentProfileRepository;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import com.carsharing.payments.domain.enums.ClaimCollectionStep;
import com.carsharing.payments.domain.model.ClaimCollectionPolicy;
import com.carsharing.payments.domain.model.TripPayment;
import java.time.Instant;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Damage claim payments, like trip payments: the attempt is stored first, the provider is asked outside any
 * transaction, and its answer is stored (retried when a webhook changed the charge in between). Nothing the browser
 * says about a payment is trusted: the answer is always read from the provider.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ClaimChargeServiceImpl implements IClaimChargeService {

    private static final Logger log = LoggerFactory.getLogger(ClaimChargeServiceImpl.class);
    private static final int ATTEMPTS = 3;

    private final ClaimChargeRepository charges;
    private final PaymentProfileRepository profiles;
    private final TripPaymentRepository tripPayments;
    private final IPaymentGateway gateway;
    private final ClaimChargeDtoMapper mapper;
    private final PaymentsProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;

    /** What the provider needs to charge, read in the first transaction. */
    private record Attempt(String key, GatewayReference payer, GatewayReference card, Amount amount,
                           Optional<GatewayReference> toCancel) {
    }

    @Override
    public void claimOwed(UUID claimId, UUID bookingId, UUID renterId, UUID hostId, String carName, BigDecimal amount,
                          String currency, long depositMinor) {
        ClaimChargeId id = mapper.toClaimChargeId(claimId);
        if (charges.existsById(id)) {
            return;
        }
        Amount owed = Amount.of(amount, currency);
        if (!owed.isPositive()) {
            return;
        }
        if (!owed.currency().equals(properties.settlementCurrency())) {
            log.error("Claim {} is in {}, but payments are only taken in {}; support settles it", claimId,
                    owed.currency(), properties.settlementCurrency());
            return;
        }
        // Claims v3: the trip's checkout says whether the renter agreed to automatic charges, and with which card.
        Optional<TripPayment> trip = tripPayments.findByBookingId(new BookingId(bookingId))
                .filter(payment -> payment.getRenterId().equals(new RenterId(renterId)));
        boolean autoChargeAllowed = trip.map(TripPayment::allowsAutomaticClaimCharges).orElse(false);
        charges.save(ClaimCharge.open(id, new RenterId(renterId), new HostId(hostId), new BookingId(bookingId),
                carName, owed, Math.min(depositMinor, owed.minor()), autoChargeAllowed,
                trip.map(TripPayment::getCardId).orElse(null), clock.instant()));
        log.info("Renter {} owes {} for damage claim {}, {} of it paid by the deposit (automatic charge allowed: {})",
                renterId, owed, claimId, depositMinor, autoChargeAllowed);
    }

    @Transactional(readOnly = true)
    @Override
    public List<ClaimChargeResponse> listMine(UUID actor) {
        return mapper.toResponses(charges.findByRenterIdOrderByDueSinceDesc(new RenterId(actor)), policy(),
                clock.instant());
    }

    @Transactional(readOnly = true)
    @Override
    public ClaimChargeResponse mine(UUID actor, UUID claimId) {
        return mapper.toResponse(owned(actor, claimId), policy(), clock.instant());
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public ClaimChargeResponse pay(UUID actor, UUID claimId, PayClaimRequest request) {
        ClaimChargeId id = mapper.toClaimChargeId(claimId);
        Attempt attempt = Objects.requireNonNull(inTransaction(() -> start(actor, claimId, request)));
        // An unfinished attempt waiting for 3-D Secure is cancelled first, so it can never charge as well.
        if (attempt.toCancel().isPresent()) {
            HoldResult cancelled = gateway.cancelClaimCharge(attempt.key(), attempt.toCancel().get());
            if (cancelled.status() == HoldStatus.CAPTURED) {
                log.info("Claim {}: the earlier attempt was paid after all", claimId);
                return respond(applyResult(id, cancelled), null);
            }
        }
        HoldResult result = gateway.chargeClaim(id, attempt.key(), attempt.payer(), attempt.card(), attempt.amount());
        log.info("Claim charge {} of renter {} ({}): {}", claimId, actor, attempt.key(), result.status());
        return respond(applyResult(id, result), result.clientToken());
    }

    private ClaimChargeResponse respond(ClaimCharge charge, String clientToken) {
        return mapper.toResponse(charge, clientToken, policy(), clock.instant());
    }

    private ClaimCollectionPolicy policy() {
        return properties.claimCollectionPolicy();
    }

    private Attempt start(UUID actor, UUID claimId, PayClaimRequest request) {
        RenterId renter = new RenterId(actor);
        ClaimCharge charge = owned(actor, claimId);
        PaymentProfile profile = profiles.findById(renter)
                .orElseThrow(() -> new BusinessRuleViolationException("Add a card first"));
        if (charge.isInterrupted()) {
            // The provider never answered the last attempt: send the same attempt again (same key, same card).
            SavedCard card = profile.card(charge.getCardId());
            return new Attempt(charge.attemptKey(), profile.getPayer(), card.getGatewayReference(),
                    charge.amountDue(), Optional.empty());
        }
        SavedCard card = profile.cardToPayWith(new SavedCardId(request.paymentMethodId()), YearMonth.now(clock));
        Optional<GatewayReference> toCancel = charge.startAttempt(renter, card, clock.instant());
        charges.save(charge);
        return new Attempt(charge.attemptKey(), profile.getPayer(), card.getGatewayReference(), charge.amountDue(),
                toCancel);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public ClaimChargeResponse confirm(UUID actor, UUID claimId) {
        ClaimCharge charge = Objects.requireNonNull(inTransaction(() -> owned(actor, claimId)));
        if (Objects.isNull(charge.getIntent()) || charge.getStatus() == ClaimChargeStatus.PAID
                || charge.getStatus() == ClaimChargeStatus.DUE) {
            return respond(charge, null);
        }
        HoldResult result = gateway.readHold(charge.getIntent());
        return respond(applyResult(charge.getId(), result), result.clientToken());
    }

    @Override
    public boolean refreshFromProvider(String intentReference) {
        Optional<ClaimCharge> found = charges.findByIntent(new GatewayReference(intentReference));
        if (found.isEmpty()) {
            return false;
        }
        ClaimCharge charge = found.get();
        apply(charge, gateway.readHold(charge.getIntent()));
        charges.save(charge);
        return true;
    }

    @Transactional(readOnly = true)
    @Override
    public Map<UUID, ClaimChargeResponse> chargesOf(Collection<UUID> claimIds) {
        if (claimIds.isEmpty()) {
            return Map.of();
        }
        return charges.findByIdIn(claimIds.stream().map(mapper::toClaimChargeId).toList()).stream()
                .collect(Collectors.toMap(charge -> charge.getId().value(), charge -> respond(charge, null)));
    }

    // --- Collection (claims v3) ------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @Override
    public List<UUID> unpaidClaimIds() {
        return charges.findByStatusNot(ClaimChargeStatus.PAID).stream().map(charge -> charge.getId().value()).toList();
    }

    /**
     * Takes every collection step that is due for this claim now, each in its own transaction; an automatic charge
     * is sent to the provider outside any transaction (like the renter's own payment).
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void collect(UUID claimId) {
        ClaimChargeId id = mapper.toClaimChargeId(claimId);
        for (int step = 0; step < ClaimCollectionStep.values().length + 1; step++) {
            Optional<Attempt> automatic = inTransaction(() -> nextCollectionStep(id));
            if (Objects.isNull(automatic)) {
                return;
            }
            automatic.ifPresent(attempt -> chargeAutomatically(id, attempt));
        }
    }

    /**
     * One due step in a transaction: the steps without the provider are taken here; an automatic charge is started
     * and returned to be sent.
     *
     * @return {@code null} when nothing (more) is due; an attempt to send; or empty when a step was taken
     */
    private Optional<Attempt> nextCollectionStep(ClaimChargeId id) {
        ClaimCharge charge = charges.findById(id).orElseThrow(() -> new ClaimChargeNotFoundException(id));
        Instant now = clock.instant();
        ClaimCollectionPolicy policy = policy();
        if (charge.isInterrupted() && charge.isLastAttemptAutomatic()) {
            // An automatic charge whose answer never came back: send it again as it was (same key, same card).
            PaymentProfile profile = profiles.findById(charge.getRenterId()).orElse(null);
            return Objects.isNull(profile) ? null : Optional.of(new Attempt(charge.attemptKey(), profile.getPayer(),
                    profile.card(charge.getCardId()).getGatewayReference(), charge.amountDue(), Optional.empty()));
        }
        Optional<ClaimCollectionStep> step = charge.collectionStep(now, policy);
        if (step.isEmpty()) {
            return null;
        }
        Optional<PaymentProfile> profile = profiles.findById(charge.getRenterId());
        Optional<SavedCard> card = profile.flatMap(found ->
                found.cardForAutomaticCharge(charge.getAutoChargeCardId(), YearMonth.now(clock)));
        Optional<Attempt> send = Optional.empty();
        switch (step.get()) {
            case REMIND -> charge.remind(now, policy, card.map(found -> found.getDetails().last4()).orElse(null));
            case MARK_OVERDUE -> charge.markOverdue(now, policy);
            case CHARGE_AUTOMATICALLY -> {
                if (card.isEmpty()) {
                    charge.noCardToChargeAutomatically(now, policy);
                } else {
                    Optional<GatewayReference> toCancel = charge.startAutomaticAttempt(card.get(), now, policy);
                    send = Optional.of(new Attempt(charge.attemptKey(), profile.get().getPayer(),
                            card.get().getGatewayReference(), charge.amountDue(), toCancel));
                }
            }
            case ESCALATE -> charge.escalate(now, policy);
            case COVER_BY_PLATFORM -> charge.coverByPlatform(now, policy);
        }
        charges.save(charge);
        log.info("Damage claim {}: {}", id, step.get());
        return send;
    }

    private void chargeAutomatically(ClaimChargeId id, Attempt attempt) {
        if (attempt.toCancel().isPresent()) {
            HoldResult cancelled = gateway.cancelClaimCharge(attempt.key(), attempt.toCancel().get());
            if (cancelled.status() == HoldStatus.CAPTURED) {
                log.info("Claim {}: the renter's unfinished payment went through after all", id);
                applyResult(id, cancelled);
                return;
            }
        }
        HoldResult result = gateway.chargeClaimOffSession(id, attempt.key(), attempt.payer(), attempt.card(),
                attempt.amount());
        log.info("Automatic charge of claim {} ({}): {}", id, attempt.key(), result.status());
        applyResult(id, result);
    }

    private ClaimCharge applyResult(ClaimChargeId id, HoldResult result) {
        return withRetry(() -> {
            ClaimCharge charge = charges.findById(id).orElseThrow(() -> new ClaimChargeNotFoundException(id));
            apply(charge, result);
            return charges.save(charge);
        });
    }

    private void apply(ClaimCharge charge, HoldResult result) {
        switch (result.status()) {
            case ACTION_REQUIRED -> charge.actionRequired(result.hold());
            case PROCESSING, AUTHORIZED -> charge.processing(result.hold());
            case CAPTURED -> charge.paid(result.hold(), result.charge(), clock.instant());
            case CANCELED -> charge.failed(result.hold(), "The payment was cancelled. You can pay again.");
            case FAILED -> charge.failed(result.hold(), result.failureReason());
        }
    }

    private ClaimCharge owned(UUID actor, UUID claimId) {
        ClaimChargeId id = mapper.toClaimChargeId(claimId);
        ClaimCharge charge = charges.findById(id).orElseThrow(() -> new ClaimChargeNotFoundException(id));
        charge.ensureOwedBy(new RenterId(actor));
        return charge;
    }

    private ClaimCharge withRetry(Supplier<ClaimCharge> work) {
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
