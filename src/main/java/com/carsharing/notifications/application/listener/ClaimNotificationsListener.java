package com.carsharing.notifications.application.listener;

import com.carsharing.claims.events.DamageClaimAnswered;
import com.carsharing.claims.events.DamageClaimDecided;
import com.carsharing.claims.events.DamageClaimFiled;
import com.carsharing.claims.events.DamageClaimWithdrawn;
import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails about damage claims (Damage claims' events, support v6 slice 3): the renter hears about a new claim and its
 * withdrawal, the host about the renter's answer, and both about our team's decision. One email per listener method,
 * so each is retried on its own.
 */
@Component
@RequiredArgsConstructor
public class ClaimNotificationsListener {

    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);
    private static final String HOST_CLAIM_PATH = "/host/claims/";
    private static final String RENTER_CLAIM_PATH = "/claims/";

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void notifyRenter(DamageClaimFiled event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DAMAGE_CLAIM_FILED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "hostName", Objects.requireNonNullElse(event.hostName(), "Your host"),
                        "claimedAmount", money(event.claimedAmount(), event.currency()),
                        "answerDueAt", moment(event.answerDueAt()),
                        "claimPath", RENTER_CLAIM_PATH + event.claimId()));
    }

    @ApplicationModuleListener
    void notifyHost(DamageClaimAnswered event) {
        String renter = Objects.requireNonNullElse(event.renterName(), "Your renter");
        String claimed = money(event.claimedAmount(), event.currency());
        String headline;
        String line;
        switch (event.answer()) {
            case "ACCEPTED" -> {
                headline = "accepted";
                line = renter + " accepted your claim of " + claimed + ". Our support team will contact you about "
                        + "the settlement.";
            }
            case "DISPUTED" -> {
                headline = "disputed";
                line = renter + " disputed your claim of " + claimed + ". Our support team will look at the evidence "
                        + "from both of you and decide. You can add anything that helps on the claim's page.";
            }
            default -> {
                headline = "no answer from the renter";
                line = renter + " didn't answer your claim of " + claimed + " in time, so our support team will look "
                        + "at it and decide.";
            }
        }
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.DAMAGE_CLAIM_ANSWERED_HOST, Map.of(
                "carName", car(event.carName()),
                "answerHeadline", headline,
                "answerLine", line,
                "claimPath", HOST_CLAIM_PATH + event.claimId()));
    }

    @ApplicationModuleListener
    void notifyHost(DamageClaimDecided event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.DAMAGE_CLAIM_DECIDED_HOST, Map.of(
                "carName", car(event.carName()),
                "renterName", "the renter",
                "outcomeLine", outcomeLine(event),
                "reason", reasonInWords(event.reason()),
                "note", event.note(),
                "claimPath", HOST_CLAIM_PATH + event.claimId()));
    }

    @ApplicationModuleListener
    void notifyRenter(DamageClaimDecided event) {
        boolean owes = Objects.nonNull(event.approvedAmount()) && event.approvedAmount().signum() > 0;
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DAMAGE_CLAIM_DECIDED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "outcomeLine", outcomeLine(event),
                        "reason", reasonInWords(event.reason()),
                        "note", event.note(),
                        "settlementLine", owes
                                ? "Our support team will contact you about paying "
                                + money(event.approvedAmount(), event.currency()) + "."
                                : "You don't owe anything for this claim.",
                        "claimPath", RENTER_CLAIM_PATH + event.claimId()));
    }

    @ApplicationModuleListener
    void notifyRenter(DamageClaimWithdrawn event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(),
                EmailTemplate.DAMAGE_CLAIM_WITHDRAWN_RENTER, Map.of(
                        "carName", car(event.carName()),
                        "claimPath", RENTER_CLAIM_PATH + event.claimId()));
    }

    private static String outcomeLine(DamageClaimDecided event) {
        String approved = money(event.approvedAmount(), event.currency());
        String claimed = money(event.claimedAmount(), event.currency());
        return switch (event.outcome()) {
            case "APPROVED" -> "approved in full, " + approved;
            case "PARTLY_APPROVED" -> "partly approved, " + approved + " of the " + claimed + " claimed";
            default -> "denied, nothing of the " + claimed + " claimed is owed";
        };
    }

    private static String reasonInWords(String reason) {
        return switch (Objects.requireNonNullElse(reason, "")) {
            case "DAMAGE_CONFIRMED" -> "the evidence shows the damage happened during the trip";
            case "PRE_EXISTING_DAMAGE" -> "the damage was there before the trip";
            case "NOT_ENOUGH_EVIDENCE" -> "there isn't enough evidence of the damage or when it happened";
            case "WEAR_AND_TEAR" -> "it is normal wear and tear";
            case "ESTIMATE_TOO_HIGH" -> "the repair estimate is higher than a fair repair";
            default -> "see our team's note below";
        };
    }

    private static String money(BigDecimal amount, String currency) {
        return Objects.isNull(amount) ? "" : amount.toPlainString() + " " + Objects.requireNonNullElse(currency, "");
    }

    private static String car(String carName) {
        return Objects.requireNonNullElse(carName, "car");
    }

    private String moment(Instant instant) {
        return MOMENT.format(instant.atZone(properties.zone()));
    }
}
