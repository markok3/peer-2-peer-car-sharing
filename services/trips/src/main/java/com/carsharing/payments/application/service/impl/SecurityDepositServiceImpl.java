package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.dto.HoldDepositRequest;
import com.carsharing.payments.application.dto.SecurityDepositResponse;
import com.carsharing.payments.application.enums.HoldStatus;
import com.carsharing.payments.application.mapper.SecurityDepositDtoMapper;
import com.carsharing.payments.application.port.HoldResult;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.port.PaymentProviderUnavailableException;
import com.carsharing.payments.application.port.RefundResult;
import com.carsharing.payments.application.service.ISecurityDepositService;
import com.carsharing.payments.domain.enums.RefundStatus;
import com.carsharing.payments.domain.enums.SecurityDepositStatus;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.PaymentProfile;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SavedCard;
import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.payments.domain.model.SecurityDeposit;
import com.carsharing.payments.domain.model.SecurityDepositId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.payments.domain.repository.PaymentProfileRepository;
import com.carsharing.payments.domain.repository.SecurityDepositRepository;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.NotFoundException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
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
 * Security deposits (security deposit v1), like claim charges: each decision is stored first (in its own short
 * transaction), the provider is asked outside any transaction with an idempotency key made from our ids, and its
 * answer is stored (retried when a webhook changed the deposit in between). Nothing the browser says about a hold is
 * trusted: the answer is always read from the provider.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SecurityDepositServiceImpl implements ISecurityDepositService {

    private static final Logger log = LoggerFactory.getLogger(SecurityDepositServiceImpl.class);
    private static final int ATTEMPTS = 3;
    private static final int MAX_STEPS = 10;

    private final SecurityDepositRepository deposits;
    private final PaymentProfileRepository profiles;
    private final TripPaymentRepository tripPayments;
    private final IPaymentGateway gateway;
    private final SecurityDepositDtoMapper mapper;
    private final PaymentsProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;

    /** A call to make at the provider, decided in a transaction. */
    private sealed interface Step {
    }

    /** Ask for a hold (the renter's, or a renewal), after cancelling an unfinished one. */
    private record SendHold(String key, GatewayReference payer, GatewayReference card, Amount amount,
                            boolean offSession, Optional<GatewayReference> toCancel) implements Step {
    }

    private record Release(GatewayReference hold, String key) implements Step {
    }

    private record Capture(GatewayReference hold, String key, long amountMinor) implements Step {
    }

    private record SendRefund(GatewayReference payment, String key, Amount amount) implements Step {
    }

    private record ReadRefund(GatewayReference refund) implements Step {
    }

    /** A step that needed no provider: decide again. */
    private record Decided() implements Step {
    }

    // --- From Booking's and Claims' events ---------------------------------------------------------------------------

    @Override
    public void bookingConfirmed(UUID bookingId, UUID renterId, UUID hostId, String carName, BigDecimal amount,
                                 String currency, LocalDate pickUpDate, UUID paymentAuthorizationId) {
        SecurityDepositId id = new SecurityDepositId(bookingId);
        if (deposits.existsById(id)) {
            return;
        }
        Amount deposit = Amount.of(amount, currency);
        if (!deposit.isPositive()) {
            return;
        }
        if (!deposit.currency().equals(properties.settlementCurrency())) {
            log.error("Booking {} asks for a deposit in {}, but payments are only taken in {}; no deposit is held",
                    bookingId, deposit.currency(), properties.settlementCurrency());
            return;
        }
        Optional<TripPayment> trip = Objects.isNull(paymentAuthorizationId) ? Optional.empty()
                : tripPayments.findById(new TripPaymentId(paymentAuthorizationId))
                        .filter(payment -> payment.getRenterId().equals(new RenterId(renterId)));
        deposits.save(SecurityDeposit.open(id, new RenterId(renterId), new HostId(hostId), carName, deposit,
                pickUpDate, trip.map(TripPayment::getCardId).orElse(null),
                trip.map(TripPayment::allowsDepositRenewals).orElse(false)));
        log.info("Booking {} has a security deposit of {}", bookingId, deposit);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void bookingCancelled(UUID bookingId) {
        SecurityDepositId id = new SecurityDepositId(bookingId);
        boolean known = Boolean.TRUE.equals(inTransaction(() -> deposits.findById(id).map(deposit -> {
            deposit.bookingCancelled(clock.instant());
            deposits.save(deposit);
            return true;
        }).orElse(false)));
        if (known) {
            lookAfterQuietly(id);
        }
    }

    @Override
    public void tripEnded(UUID bookingId, Instant endedAt) {
        deposits.findById(new SecurityDepositId(bookingId)).ifPresent(deposit -> {
            deposit.tripEnded(endedAt, properties.deposit().releaseAfter());
            deposits.save(deposit);
        });
    }

    @Override
    public void claimFiled(UUID claimId, UUID bookingId, BigDecimal claimed, String currency) {
        deposits.findById(new SecurityDepositId(bookingId)).ifPresent(deposit -> {
            long claimedMinor = deposit.getAmount().currency().equals(currency) ? Amount.of(claimed, currency).minor()
                    : deposit.getAmount().minor();
            if (deposit.claimFiled(claimId, claimedMinor, clock.instant())) {
                log.info("Deposit of booking {} is kept for damage claim {}", bookingId, claimId);
            }
            deposits.save(deposit);
        });
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public boolean claimSettled(UUID claimId, UUID bookingId, BigDecimal owed, String currency) {
        return settle(claimId, new SecurityDepositId(bookingId), owed, currency);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void claimClosed(UUID claimId, UUID bookingId) {
        settle(claimId, new SecurityDepositId(bookingId), null, null);
    }

    /** {@code owed} {@code null}: nothing is owed. */
    private boolean settle(UUID claimId, SecurityDepositId id, BigDecimal owed, String currency) {
        boolean takesPart = Boolean.TRUE.equals(withRetry(() -> deposits.findById(id).map(deposit -> {
            if (Objects.nonNull(owed) && !deposit.getAmount().currency().equals(currency)) {
                return false;
            }
            long owedMinor = Objects.isNull(owed) ? 0 : Amount.of(owed, currency).minor();
            boolean part = deposit.claimOwed(claimId, owedMinor, clock.instant());
            deposits.save(deposit);
            return part;
        }).orElse(false)));
        if (takesPart) {
            log.info("Deposit {} settles damage claim {} (owed {} {})", id, claimId,
                    Objects.requireNonNullElse(owed, BigDecimal.ZERO), currency);
            lookAfterQuietly(id);
        }
        return takesPart;
    }

    // --- Renters and hosts ----------------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @Override
    public Optional<SecurityDepositResponse> get(UUID actor, UUID bookingId) {
        return deposits.findById(new SecurityDepositId(bookingId)).map(deposit -> {
            deposit.ensureVisibleTo(actor);
            return respond(deposit, null);
        });
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public SecurityDepositResponse hold(UUID actor, UUID bookingId, HoldDepositRequest request) {
        SecurityDepositId id = new SecurityDepositId(bookingId);
        SendHold send = Objects.requireNonNull(inTransaction(() -> startHold(actor, id, request)));
        HoldResult result = sendHold(id, send);
        SecurityDeposit deposit = applyHold(id, result);
        lookAfterQuietly(id);
        return respond(deposit, result.status() == HoldStatus.ACTION_REQUIRED ? result.clientToken() : null);
    }

    private SendHold startHold(UUID actor, SecurityDepositId id, HoldDepositRequest request) {
        SecurityDeposit deposit = owned(id);
        RenterId renter = new RenterId(actor);
        PaymentProfile profile = profiles.findById(renter)
                .orElseThrow(() -> new BusinessRuleViolationException("Add a card first"));
        if (deposit.isInterrupted()) {
            // The provider never answered the last hold: send the same attempt again (same key, same card).
            return new SendHold(deposit.attemptKey(), profile.getPayer(),
                    profile.card(deposit.getCardId()).getGatewayReference(), deposit.getAmount(),
                    deposit.isLastAttemptAutomatic(), Optional.empty());
        }
        SavedCard card = Objects.nonNull(request) && Objects.nonNull(request.paymentMethodId())
                ? profile.cardToPayWith(new SavedCardId(request.paymentMethodId()), YearMonth.now(clock))
                : profile.cardForAutomaticCharge(deposit.getCardId(), YearMonth.now(clock))
                        .orElseThrow(() -> new BusinessRuleViolationException("Add a card first"));
        Optional<GatewayReference> toCancel = deposit.startHold(renter, card, clock.instant(), properties.zone(),
                properties.deposit().renewBefore());
        deposits.save(deposit);
        return new SendHold(deposit.attemptKey(), profile.getPayer(), card.getGatewayReference(),
                deposit.getAmount(), false, toCancel);
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public SecurityDepositResponse confirm(UUID actor, UUID bookingId) {
        SecurityDepositId id = new SecurityDepositId(bookingId);
        SecurityDeposit deposit = Objects.requireNonNull(inTransaction(() -> {
            SecurityDeposit found = owned(id);
            found.ensureRenter(new RenterId(actor));
            return found;
        }));
        if (!deposit.isAttemptInFlight() || Objects.isNull(deposit.getAttemptIntent())) {
            return respond(deposit, null);
        }
        HoldResult result = gateway.readHold(deposit.getAttemptIntent());
        SecurityDeposit updated = applyHold(id, result);
        lookAfterQuietly(id);
        return respond(updated, result.status() == HoldStatus.ACTION_REQUIRED ? result.clientToken() : null);
    }

    // --- Booking's port, staff, webhooks ----------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @Override
    public boolean isSecured(UUID bookingId) {
        return deposits.findById(new SecurityDepositId(bookingId))
                .map(deposit -> deposit.isSecured(clock.instant())).orElse(false);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<SecurityDepositResponse> forStaff(UUID bookingId) {
        return deposits.findById(new SecurityDepositId(bookingId)).map(deposit -> respond(deposit, null));
    }

    @Override
    public boolean refreshFromProvider(String intentReference) {
        GatewayReference reference = new GatewayReference(intentReference);
        Optional<SecurityDeposit> found = deposits.findByAttemptIntent(reference).or(() -> deposits.findByHold(reference));
        if (found.isEmpty()) {
            return false;
        }
        SecurityDeposit deposit = found.get();
        if (reference.equals(deposit.getAttemptIntent())) {
            apply(deposit, gateway.readHold(reference));
            deposits.save(deposit);
        }
        // A change of the current hold (captured, cancelled, expired) is taken up by the job, which reads it again.
        return true;
    }

    @Override
    public boolean refreshRefundFromProvider(String refundReference) {
        GatewayReference reference = new GatewayReference(refundReference);
        Optional<SecurityDeposit> found = deposits.findByRefund(reference);
        if (found.isEmpty()) {
            return false;
        }
        SecurityDeposit deposit = found.get();
        applyRefund(deposit, gateway.readRefund(reference));
        deposits.save(deposit);
        return true;
    }

    // --- The job ----------------------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @Override
    public List<UUID> depositsToLookAfter() {
        return deposits.findByDoneFalse().stream().map(deposit -> deposit.getId().value()).toList();
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @Override
    public void lookAfter(UUID bookingId) {
        SecurityDepositId id = new SecurityDepositId(bookingId);
        for (int count = 0; count < MAX_STEPS; count++) {
            Step step = withRetry(() -> nextStep(id));
            if (Objects.isNull(step)) {
                return;
            }
            switch (step) {
                case SendHold send -> applyHold(id, sendHold(id, send));
                case Release release -> {
                    HoldResult result = gateway.releaseDeposit(release.key(), release.hold());
                    log.info("Deposit {}: hold {} let go ({})", id, release.hold(), result.status());
                    update(id, deposit -> deposit.releasedAtProvider(release.hold()));
                }
                case Capture capture -> {
                    HoldResult result = gateway.captureDeposit(capture.key(), capture.hold(), capture.amountMinor());
                    log.info("Deposit {}: {} taken from the hold ({})", id, capture.amountMinor(), result.status());
                    if (result.status() == HoldStatus.AUTHORIZED || result.status() == HoldStatus.PROCESSING) {
                        return; // not taken yet: tried again later
                    }
                    update(id, deposit -> {
                        if (result.status() == HoldStatus.CAPTURED) {
                            deposit.captured(result.charge(), capture.amountMinor(), clock.instant());
                        } else {
                            deposit.captureFailed(clock.instant());
                        }
                    });
                }
                case SendRefund refund -> {
                    RefundResult result = gateway.refundDeposit(refund.key(), refund.payment(), refund.amount());
                    log.info("Deposit {}: {} sent back ({})", id, refund.amount(), result.outcome());
                    update(id, deposit -> applyRefund(deposit, result));
                }
                case ReadRefund read -> {
                    RefundResult result = gateway.readRefund(read.refund());
                    update(id, deposit -> applyRefund(deposit, result));
                    return; // still pending: read again on the next run
                }
                case Decided ignored -> {
                    // a step without the provider was taken: decide the next one
                }
            }
        }
    }

    /**
     * What to do next for this deposit, if anything; steps without the provider are taken here. Calls to the
     * provider come first (an interrupted hold, a hold to let go, a capture, a refund), then what time decides.
     *
     * @return {@code null} when nothing is due
     */
    private Step nextStep(SecurityDepositId id) {
        SecurityDeposit deposit = deposits.findById(id).orElse(null);
        if (Objects.isNull(deposit)) {
            return null;
        }
        Instant now = clock.instant();
        Duration renewBefore = properties.deposit().renewBefore();
        if (deposit.isInterrupted()) {
            Optional<PaymentProfile> profile = profiles.findById(deposit.getRenterId());
            return profile.<Step>map(found -> new SendHold(deposit.attemptKey(), found.getPayer(),
                    found.card(deposit.getCardId()).getGatewayReference(), deposit.getAmount(),
                    deposit.isLastAttemptAutomatic(), Optional.empty())).orElse(null);
        }
        if (Objects.nonNull(deposit.getReleasePending())) {
            return new Release(deposit.getReleasePending(),
                    "deposit:%s:release:%s".formatted(id, deposit.getReleasePending()));
        }
        if (deposit.getStatus() == SecurityDepositStatus.CAPTURING) {
            return new Capture(deposit.getHold(), deposit.captureKey(), deposit.getCaptureMinor());
        }
        if (deposit.isRefundDue()) {
            return new SendRefund(deposit.getHold(), deposit.refundKey(), deposit.refundAmount());
        }
        if (deposit.getRefundStatus() == RefundStatus.PENDING) {
            return new ReadRefund(deposit.getRefund());
        }
        if (deposit.isSecuringDue(now, renewBefore)) {
            deposit.startSecuring(now, renewBefore);
            deposits.save(deposit);
            log.info("Deposit {}: the hold runs out during claim {}; its money is taken and kept", id,
                    deposit.getClaimId());
            return new Decided();
        }
        if (deposit.isRenewalDue(now, renewBefore)) {
            Optional<PaymentProfile> profile = profiles.findById(deposit.getRenterId());
            Optional<SavedCard> card = profile.flatMap(found ->
                    found.cardForAutomaticCharge(deposit.getCardId(), YearMonth.now(clock)));
            if (card.isEmpty()) {
                deposit.noCardToRenew(now, renewBefore);
                deposits.save(deposit);
                return new Decided();
            }
            deposit.startRenewal(card.get(), now, renewBefore);
            deposits.save(deposit);
            log.info("Deposit {}: renewing the hold that runs out at {}", id, deposit.getHoldExpiresAt());
            return new SendHold(deposit.attemptKey(), profile.get().getPayer(), card.get().getGatewayReference(),
                    deposit.getAmount(), true, Optional.empty());
        }
        if (deposit.isReleaseDue(now)) {
            deposit.release(now);
            deposits.save(deposit);
            log.info("Deposit {}: no claim within {} of the return; released", id,
                    properties.deposit().releaseAfter());
            return new Decided();
        }
        if (deposit.isExpired(now)) {
            deposit.lapse(now);
            deposits.save(deposit);
            log.warn("Deposit {}: the hold ran out before it was renewed; lapsed", id);
            return new Decided();
        }
        return null;
    }

    // --- Provider answers -------------------------------------------------------------------------------------------

    private HoldResult sendHold(SecurityDepositId id, SendHold send) {
        send.toCancel().ifPresent(unfinished -> {
            HoldResult cancelled = gateway.releaseDeposit(send.key() + ":cancel", unfinished);
            log.info("Deposit {}: unfinished hold {} cancelled ({})", id, unfinished, cancelled.status());
        });
        HoldResult result = gateway.holdDeposit(id, send.key(), send.payer(), send.card(), send.amount(),
                send.offSession());
        log.info("Deposit {} hold ({}, {}): {}", id, send.key(), send.offSession() ? "renewal" : "renter",
                result.status());
        return result;
    }

    private SecurityDeposit applyHold(SecurityDepositId id, HoldResult result) {
        SecurityDeposit deposit = withRetry(() -> {
            SecurityDeposit found = deposits.findById(id).orElseThrow(() -> notFound(id));
            apply(found, result);
            return deposits.save(found);
        });
        return Objects.requireNonNull(deposit);
    }

    /** Stores the provider's answer about a hold attempt; a hold nobody wants any more is let go. */
    private void apply(SecurityDeposit deposit, HoldResult result) {
        Instant now = clock.instant();
        switch (result.status()) {
            case ACTION_REQUIRED -> deposit.holdActionRequired(result.hold());
            case PROCESSING -> deposit.holdPending(result.hold());
            case AUTHORIZED -> {
                if (!deposit.holdAuthorized(result.hold(), result.expiresAt(), now)) {
                    log.warn("Deposit {}: hold {} came too late; letting it go", deposit.getId(), result.hold());
                    gateway.releaseDeposit("deposit:%s:unwanted:%s".formatted(deposit.getId(), result.hold()),
                            result.hold());
                }
            }
            case CANCELED -> deposit.holdFailed(result.hold(), "The hold was cancelled. You can try again.", now);
            case FAILED -> deposit.holdFailed(result.hold(), result.failureReason(), now);
            case CAPTURED -> log.error("Deposit {}: hold {} was charged at once, which never happens for a hold",
                    deposit.getId(), result.hold());
        }
    }

    private void applyRefund(SecurityDeposit deposit, RefundResult result) {
        switch (result.outcome()) {
            case SUCCEEDED -> deposit.refundSucceeded(result.refund(), clock.instant());
            case PENDING -> deposit.refundSent(result.refund());
            case FAILED -> {
                log.error("Deposit {}: refund {} failed: {}", deposit.getId(), result.refund(),
                        result.failureReason());
                deposit.refundFailed(result.refund(), result.failureReason());
            }
        }
    }

    // --- Helpers ----------------------------------------------------------------------------------------------------

    /** Provider steps right after a change; when the provider can't be reached, the job tries again. */
    private void lookAfterQuietly(SecurityDepositId id) {
        try {
            lookAfter(id.value());
        } catch (PaymentProviderUnavailableException unavailable) {
            log.warn("Deposit {}: the provider is unreachable; the job tries again", id);
        }
    }

    private SecurityDepositResponse respond(SecurityDeposit deposit, String clientToken) {
        return mapper.toResponse(deposit, clientToken, properties.zone(), clock.instant(),
                properties.deposit().renewBefore());
    }

    private SecurityDeposit owned(SecurityDepositId id) {
        return deposits.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(SecurityDepositId id) {
        return new NotFoundException("Security deposit of booking", id);
    }

    private void update(SecurityDepositId id, Consumer<SecurityDeposit> change) {
        withRetry(() -> {
            SecurityDeposit deposit = deposits.findById(id).orElseThrow(() -> notFound(id));
            change.accept(deposit);
            return deposits.save(deposit);
        });
    }

    private <T> T withRetry(Supplier<T> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> work.get());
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
