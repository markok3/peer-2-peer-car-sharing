package com.carsharing.support.application.listener;

import com.carsharing.claims.events.DamageClaimAnswered;
import com.carsharing.claims.events.DamageClaimDecided;
import com.carsharing.claims.events.DamageClaimFiled;
import com.carsharing.claims.events.DamageClaimWithdrawn;
import com.carsharing.payments.events.ClaimAutoChargeFailed;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargeEscalated;
import com.carsharing.payments.events.ClaimChargeOverdue;
import com.carsharing.payments.events.ClaimChargePaid;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositKeptForClaim;
import com.carsharing.support.application.service.IClaimCaseService;
import com.carsharing.support.domain.enums.ClaimCaseStage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Every damage claim is support's work from the start (claims v2, like an escalated Airbnb Resolution Center
 * request): filing it opens a staff-only case about the host, and each step of the claim and its payment adds a line
 * and moves the case. Claims and Payments decide; Support only follows.
 */
@Component("supportClaimEventsListener")
@RequiredArgsConstructor
public class ClaimEventsListener {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'", Locale.ROOT)
            .withZone(ZoneOffset.UTC);

    private final IClaimCaseService claimCases;

    @ApplicationModuleListener
    void on(DamageClaimFiled event) {
        claimCases.claimFiled(event.eventId(), event.claimId(), event.hostId(), event.hostName(), event.bookingId(),
                subject(event.carName(), money(event.claimedAmount(), event.currency())),
                ("%s filed a damage claim of %s for the %s. The renter can accept or dispute it until %s; nothing to "
                        + "do until then. Claim %s.").formatted(event.hostName(),
                        money(event.claimedAmount(), event.currency()), event.carName(), when(event.answerDueAt()),
                        event.claimId()));
    }

    @ApplicationModuleListener
    void on(DamageClaimAnswered event) {
        String claimed = money(event.claimedAmount(), event.currency());
        String subject = subject(event.carName(), claimed);
        switch (event.answer()) {
            case "ACCEPTED" -> progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject,
                    "The renter accepted the claim of %s. Waiting for the renter's payment.".formatted(claimed),
                    ClaimCaseStage.WAITING);
            case "DISPUTED" -> progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject,
                    "The renter disputed the claim. Decide it on the claim's page.", ClaimCaseStage.NEEDS_DECISION);
            default -> progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject,
                    "The renter didn't answer in time. Decide the claim on its page.", ClaimCaseStage.NEEDS_DECISION);
        }
    }

    @ApplicationModuleListener
    void on(DamageClaimDecided event) {
        String claimed = money(event.claimedAmount(), event.currency());
        boolean denied = Objects.isNull(event.approvedAmount()) || event.approvedAmount().signum() == 0;
        String line = denied
                ? "Decided: denied (%s). The renter owes nothing.".formatted(label(event.reason()))
                : "Decided: %s of %s approved (%s). Waiting for the renter's payment.".formatted(
                        money(event.approvedAmount(), event.currency()), claimed, label(event.reason()));
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), claimed),
                line, denied ? ClaimCaseStage.SETTLED : ClaimCaseStage.WAITING);
    }

    @ApplicationModuleListener
    void on(DamageClaimWithdrawn event) {
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(),
                "Damage claim: " + event.carName(), "The host withdrew the claim.", ClaimCaseStage.SETTLED);
    }

    @ApplicationModuleListener
    void on(ClaimChargePaid event) {
        String paid = money(minor(event.amountMinor()), event.currency());
        if (event.amountMinor() <= 0) {
            // Security deposit v1: the renter's deposit paid all of it.
            String fromDeposit = money(minor(event.depositMinor()), event.currency());
            progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(),
                    subject(event.carName(), fromDeposit), ("The renter's security deposit paid the whole claim (%s). "
                            + "It is in the host's balance and goes out with their payouts.").formatted(fromDeposit),
                    ClaimCaseStage.SETTLED);
            return;
        }
        String how = event.automatic() ? "Their card was charged automatically: " + paid + "."
                : "The renter paid " + paid + ".";
        if (event.depositMinor() > 0) {
            how += " Their security deposit had paid " + money(minor(event.depositMinor()), event.currency())
                    + " of the claim.";
        }
        String line = event.coveredByPlatform()
                ? how + " The protection fund had already paid the host; the money goes back to the fund."
                : how + " It is in the host's balance and goes out with their payouts.";
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), paid),
                line, ClaimCaseStage.SETTLED);
    }

    // --- The renter's security deposit (security deposit v1) --------------------------------------------------------

    /**
     * Published the moment the claim is filed, so it races the filing that opens the case. Not in a transaction of
     * its own: each try is one, and a try that lost the race to open the case finds it the second time.
     */
    @Async
    @TransactionalEventListener
    void on(SecurityDepositKeptForClaim event) {
        String held = money(minor(event.amountMinor()), event.currency());
        Runnable line = () -> progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(),
                "Damage claim: " + event.carName(),
                "The renter's security deposit of %s stays on hold on their card until the claim is settled."
                        .formatted(held), ClaimCaseStage.UNCHANGED);
        try {
            line.run();
        } catch (DataIntegrityViolationException openedMeanwhile) {
            line.run();
        }
    }

    @ApplicationModuleListener
    void on(SecurityDepositApplied event) {
        if (event.appliedMinor() >= event.claimOwedMinor()) {
            return; // the claim is paid in full: ClaimChargePaid says so
        }
        String applied = money(minor(event.appliedMinor()), event.currency());
        String rest = money(minor(event.claimOwedMinor() - event.appliedMinor()), event.currency());
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), rest),
                "The renter's security deposit paid %s of the claim. They owe the other %s, to pay in their Resolution centre."
                        .formatted(applied, rest), ClaimCaseStage.WAITING);
    }

    // --- Collecting an unpaid claim (claims v3) ---------------------------------------------------------------------

    @ApplicationModuleListener
    void on(ClaimChargeOverdue event) {
        String owed = money(minor(event.amountMinor()), event.currency());
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), owed),
                ("The renter hasn't paid %s and the claim is overdue: they can't book new trips until they pay. %s")
                        .formatted(owed, event.autoCharge()
                                ? "Their card is being charged automatically, as they agreed at checkout."
                                : "They didn't agree to automatic charges, so only they can pay it."),
                ClaimCaseStage.UNCHANGED);
    }

    @ApplicationModuleListener
    void on(ClaimAutoChargeFailed event) {
        String owed = money(minor(event.amountMinor()), event.currency());
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), owed),
                "The automatic charge of %s failed: %s %s".formatted(owed, event.reason(),
                        Objects.isNull(event.nextTryAt()) ? "No more automatic tries."
                                : "Next try " + when(event.nextTryAt()) + "."),
                ClaimCaseStage.UNCHANGED);
    }

    @ApplicationModuleListener
    void on(ClaimChargeEscalated event) {
        String owed = money(minor(event.amountMinor()), event.currency());
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), owed),
                ("The renter still hasn't paid %s, owed since %s. Contact them, and consider suspending their account "
                        + "(reason: unpaid damage claim) from the trip's renter. If it stays unpaid, our protection fund "
                        + "pays the host automatically.").formatted(owed, when(event.dueSince())),
                ClaimCaseStage.NEEDS_DECISION);
    }

    @ApplicationModuleListener
    void on(ClaimChargeCoveredByPlatform event) {
        String owed = money(minor(event.amountMinor()), event.currency());
        progress(event.eventId(), event.claimId(), event.hostId(), event.bookingId(), subject(event.carName(), owed),
                ("Our protection fund paid the host %s; it goes out with their payouts. The renter still owes it and "
                        + "can't book until they pay.").formatted(owed),
                ClaimCaseStage.UNCHANGED);
    }

    private static BigDecimal minor(long amountMinor) {
        return BigDecimal.valueOf(amountMinor, 2);
    }

    private void progress(UUID eventId, UUID claimId, UUID hostId,
                          UUID bookingId, String subject, String line, ClaimCaseStage stage) {
        claimCases.claimProgressed(eventId, claimId, hostId, bookingId, subject, line, stage);
    }

    private static String subject(String carName, String amount) {
        return "Damage claim: %s, %s".formatted(carName, amount);
    }

    private static String money(BigDecimal amount, String currency) {
        return "%s %s".formatted(Objects.requireNonNullElse(amount, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                .toPlainString(), Objects.requireNonNullElse(currency, "").toUpperCase(Locale.ROOT));
    }

    private static String when(Instant at) {
        return Objects.isNull(at) ? "the deadline" : WHEN.format(at);
    }

    private static String label(String value) {
        return Objects.isNull(value) ? "no reason given" : value.toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
