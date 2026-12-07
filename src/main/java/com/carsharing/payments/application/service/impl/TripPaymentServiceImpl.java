package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.dto.TripAuthorizationRequest;
import com.carsharing.payments.application.dto.TripAuthorizationResponse;
import com.carsharing.payments.application.dto.TripPaymentResponse;
import com.carsharing.payments.application.mapper.TripPaymentDtoMapper;
import com.carsharing.payments.application.port.HoldResult;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.port.ITripQuotes;
import com.carsharing.payments.application.port.TripPriceQuote;
import com.carsharing.payments.application.service.ITripPaymentService;
import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.domain.exception.TripPaymentNotFoundException;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.PaymentProfile;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SavedCard;
import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.payments.domain.repository.PaymentProfileRepository;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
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
 * Use cases of trip payments. Thin: the rules are in {@link TripPayment} and {@link PaymentProfile}.
 * <p>
 * Money moves at the provider <em>outside</em> database transactions (plan v3, security rule 9): the payment is stored
 * first ({@code AUTHORIZING}), then the provider is asked with the payment's id as idempotency key, then the answer is
 * stored in a new short transaction. A crash in between leaves {@code AUTHORIZING}, which {@code UnlinkedHoldsJob}
 * finishes with the same key and releases. Answers are applied forward only, so a webhook that arrives at the same
 * time changes nothing twice; a lost optimistic-lock race is retried.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class TripPaymentServiceImpl implements ITripPaymentService {

    private static final Logger log = LoggerFactory.getLogger(TripPaymentServiceImpl.class);

    /** An authorization that never reached the provider can be finished with its idempotency key for 24 hours. */
    private static final Duration IDEMPOTENCY_KEY_LIFETIME = Duration.ofHours(23);
    private static final Set<TripPaymentStatus> OPEN = Set.of(TripPaymentStatus.AUTHORIZING,
            TripPaymentStatus.ACTION_REQUIRED, TripPaymentStatus.AUTHORIZED);
    private static final int ATTEMPTS = 3;

    private final TripPaymentRepository payments;
    private final PaymentProfileRepository profiles;
    private final ITripQuotes tripQuotes;
    private final IPaymentGateway gateway;
    private final TripPaymentDtoMapper mapper;
    private final PaymentsProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;

    /** What the provider needs to place the hold, read in the first transaction. */
    private record Started(TripPaymentId id, GatewayReference payer, GatewayReference card, Amount amount) {
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public TripAuthorizationResponse authorize(UUID actor, TripAuthorizationRequest request) {
        RenterId renterId = new RenterId(actor);
        Started started = Objects.requireNonNull(transactions.execute(status -> start(renterId, request)));
        HoldResult result = gateway.authorize(started.id(), started.payer(), started.card(), started.amount());
        log.info("Trip payment {} of renter {}: hold {} is {}", started.id(), renterId, result.hold(),
                result.status());
        return mapper.toAuthorizationResponse(applyResult(started.id(), result, "RELEASED_BY_PROVIDER"),
                result.clientToken());
    }

    private Started start(RenterId renterId, TripAuthorizationRequest request) {
        DateRange period = mapper.toPeriod(request);
        PaymentProfile profile = profiles.findById(renterId)
                .orElseThrow(() -> new BusinessRuleViolationException("Add a card first"));
        Instant now = clock.instant();
        SavedCard card = profile.startTripPayment(new SavedCardId(request.paymentMethodId()), YearMonth.now(clock),
                now);
        TripPriceQuote quote = tripQuotes.quote(renterId, mapper.toListingId(request.listingId()), period)
                .orElseThrow(() -> new BusinessRuleViolationException("This car can't be booked"));
        if (!quote.bookable()) {
            throw new BusinessRuleViolationException(quote.notBookableReason());
        }
        TripPayment payment = TripPayment.start(TripPaymentId.newId(), renterId, quote.listingId(), quote.hostId(),
                quote.period(), quote.carName(), quote.price(), card, properties.settlementCurrency(), now);
        profiles.save(profile);
        payments.save(payment);
        return new Started(payment.getId(), profile.getPayer(), card.getGatewayReference(), payment.getAmount());
    }

    /** Reads the hold back from the provider; nothing the browser says about it is trusted. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public TripAuthorizationResponse confirm(UUID actor, UUID authorizationId) {
        TripPaymentId id = mapper.toTripPaymentId(authorizationId);
        TripPayment payment = inTransaction(() -> payments.findByIdAndRenterId(id, new RenterId(actor))
                .orElseThrow(() -> new TripPaymentNotFoundException(id)));
        if (!payment.canBeVoided() || payment.getStatus() == TripPaymentStatus.AUTHORIZED
                || Objects.isNull(payment.getHold())) {
            return mapper.toAuthorizationResponse(payment, null);
        }
        HoldResult result = gateway.readHold(payment.getHold());
        return mapper.toAuthorizationResponse(applyResult(id, result, "RELEASED_BY_PROVIDER"), result.clientToken());
    }

    @Transactional(readOnly = true)
    @Override
    public List<TripPaymentResponse> listMine(UUID actor) {
        return mapper.toResponses(payments.findByRenterIdAndBookingIdIsNotNullOrderByStartedAtDesc(
                new RenterId(actor)));
    }

    @Override
    public void linkToBooking(UUID authorizationId, UUID bookingId) {
        TripPayment payment = load(mapper.toTripPaymentId(authorizationId));
        payment.linkTo(mapper.toBookingId(bookingId));
        payments.save(payment);
        log.info("Trip payment {} pays for booking {}", authorizationId, bookingId);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void capture(UUID authorizationId, UUID bookingId) {
        TripPaymentId id = mapper.toTripPaymentId(authorizationId);
        BookingId booking = mapper.toBookingId(bookingId);
        TripPayment payment = withRetry(() -> {
            TripPayment linked = load(id);
            linked.linkTo(booking);
            return payments.save(linked);
        });
        if (payment.getStatus() == TripPaymentStatus.CAPTURED) {
            return;
        }
        if (!payment.isChargeable(clock.instant())) {
            log.error("Booking {} is confirmed but its payment {} can't be charged ({}); staff must follow up",
                    bookingId, authorizationId, payment.getStatus());
            withRetry(() -> {
                TripPayment open = load(id);
                open.failed(null, "The hold on the card expired before it was charged", clock.instant());
                return payments.save(open);
            });
            return;
        }
        HoldResult result = gateway.capture(id, payment.getHold());
        log.info("Trip payment {} for booking {}: charge is {}", id, bookingId, result.status());
        applyResult(id, result, "RELEASED_BY_PROVIDER");
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void release(UUID authorizationId, String reason) {
        TripPaymentId id = mapper.toTripPaymentId(authorizationId);
        TripPayment payment = inTransaction(() -> load(id));
        if (payment.getStatus() == TripPaymentStatus.CAPTURED) {
            log.warn("Trip payment {} was already charged; it is refunded instead ({}, payments slice 3)", id, reason);
            return;
        }
        if (!payment.canBeVoided()) {
            return;
        }
        if (Objects.isNull(payment.getHold())) {
            releaseUnlinked(authorizationId);
            return;
        }
        HoldResult result = gateway.release(id, payment.getHold());
        log.info("Trip payment {} released ({}): hold is {}", id, reason, result.status());
        applyResult(id, result, reason);
    }

    @Override
    public void refreshFromProvider(String holdReference) {
        Optional<TripPayment> found = payments.findByHold(new GatewayReference(holdReference));
        if (found.isEmpty()) {
            log.info("No trip payment has hold {} (yet); nothing to update", holdReference);
            return;
        }
        TripPayment payment = found.get();
        apply(payment, gateway.readHold(payment.getHold()), "RELEASED_BY_PROVIDER");
        payments.save(payment);
    }

    @Transactional(readOnly = true)
    @Override
    public List<UUID> unlinkedSince(Instant before) {
        return payments.findUnlinked(OPEN, before).stream().map(TripPaymentId::value).toList();
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void releaseUnlinked(UUID authorizationId) {
        TripPaymentId id = mapper.toTripPaymentId(authorizationId);
        TripPayment payment = inTransaction(() -> load(id));
        if (Objects.nonNull(payment.getBookingId()) || !payment.canBeVoided()) {
            return;
        }
        if (Objects.isNull(payment.getHold())) {
            if (payment.getStartedAt().isBefore(clock.instant().minus(IDEMPOTENCY_KEY_LIFETIME))) {
                withRetry(() -> {
                    TripPayment stale = load(id);
                    stale.failed(null, "The payment was interrupted. Nothing was charged.", clock.instant());
                    return payments.save(stale);
                });
                return;
            }
            // A crash interrupted the authorization: ask again with the same key to learn the hold, then release it.
            PaymentProfile profile = inTransaction(() -> profiles.findById(payment.getRenterId()).orElseThrow());
            HoldResult result = gateway.authorize(id, profile.getPayer(),
                    profile.card(payment.getCardId()).getGatewayReference(), payment.getAmount());
            TripPayment finished = applyResult(id, result, "NOT_USED");
            if (!finished.canBeVoided() || Objects.isNull(finished.getHold())) {
                return;
            }
        }
        TripPayment current = inTransaction(() -> load(id));
        HoldResult result = gateway.release(id, current.getHold());
        log.info("Unused trip payment {} released: hold is {}", id, result.status());
        applyResult(id, result, "NOT_USED");
    }

    /** Applies the provider's answer in a new transaction, retrying if a webhook updated the payment meanwhile. */
    private TripPayment applyResult(TripPaymentId id, HoldResult result, String releaseReason) {
        return withRetry(() -> {
            TripPayment payment = load(id);
            apply(payment, result, releaseReason);
            return payments.save(payment);
        });
    }

    /** Translates the provider's answer into the aggregate's words; the aggregate ignores what is not news. */
    private void apply(TripPayment payment, HoldResult result, String releaseReason) {
        Instant now = clock.instant();
        switch (result.status()) {
            case ACTION_REQUIRED -> payment.actionRequired(result.hold());
            case PROCESSING -> payment.recordHold(result.hold());
            case AUTHORIZED -> payment.authorized(result.hold(), result.expiresAt(), now);
            case CAPTURED -> {
                payment.recordHold(result.hold());
                payment.captured(now);
            }
            case CANCELED -> {
                payment.recordHold(result.hold());
                payment.voided(releaseReason, now);
            }
            case FAILED -> payment.failed(result.hold(), result.failureReason(), now);
        }
    }

    private TripPayment withRetry(Supplier<TripPayment> work) {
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

    private TripPayment load(TripPaymentId id) {
        return payments.findById(id).orElseThrow(() -> new TripPaymentNotFoundException(id));
    }
}
