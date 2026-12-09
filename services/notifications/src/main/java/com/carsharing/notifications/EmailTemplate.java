package com.carsharing.notifications;

import java.util.Set;

/**
 * The emails the platform sends. Each one is a plain-text file {@code notifications/email/<file>.txt} on the
 * classpath: the first line is {@code Subject: ...}, the rest is the body; {@code {name}} marks a placeholder.
 * Every template may use {@code {appUrl}} (the frontend's address, added automatically) and {@code {firstName}}
 * (added when Notifications sends to an account); the other placeholders listed here must be in the model.
 */
public enum EmailTemplate {

    WELCOME_RENTER("welcome-renter"),
    WELCOME_HOST("welcome-host"),
    HOST_ACTIVATED("host-activated"),
    DRIVER_LICENSE_VERIFIED("driver-license-verified", "licenseExpiresOn"),
    LICENSE_CHECK_RETRY("license-check-retry", "hint"),
    /** Statement of reasons (support v6): what was decided, why, and how to appeal. */
    ACCOUNT_SUSPENDED("account-suspended", "reason", "statement", "appealUntil", "appealPath"),
    ACCOUNT_TERMINATED("account-terminated", "reason", "statement", "appealUntil", "appealPath"),
    ACCOUNT_REINSTATED("account-reinstated", "note"),
    /** To the host: our team removed one of their cars from the platform, why, and how to ask us to look again. */
    LISTING_REMOVED("listing-removed", "carName", "reason", "statement", "supportPath"),
    LISTING_RESTORED("listing-restored", "carName", "note", "vehiclesPath"),
    /** To the new address: the link that confirms an email change ({@code confirmPath} holds the token). */
    EMAIL_CHANGE_VERIFY("email-change-verify", "newEmail", "confirmPath", "expiresAt"),
    /** To the current address: someone asked to move the account to another email. */
    EMAIL_CHANGE_REQUESTED_NOTICE("email-change-requested-notice", "newEmail", "settingsPath"),
    /** To the old address: the account's email was changed. */
    EMAIL_CHANGED_NOTICE("email-changed-notice", "newEmail"),
    PASSWORD_CHANGED("password-changed", "settingsPath"),
    BOOKING_CONFIRMED_RENTER("booking-confirmed-renter", "bookingId", "startDate", "endDate", "totalPrice"),
    BOOKING_CONFIRMED_HOST("booking-confirmed-host", "bookingId", "startDate", "endDate", "totalPrice"),
    BOOKING_REQUESTED_HOST("booking-requested-host", "bookingId", "renterFirstName", "carName", "city", "startDate",
            "endDate", "totalPrice", "responseDeadline"),
    BOOKING_REQUESTED_RENTER("booking-requested-renter", "bookingId", "carName", "city", "startDate", "endDate",
            "totalPrice", "responseDeadline"),
    BOOKING_ACCEPTED_RENTER("booking-accepted-renter", "bookingId", "carName", "city", "startDate", "endDate",
            "totalPrice"),
    BOOKING_DECLINED_RENTER("booking-declined-renter", "carName", "startDate", "endDate", "hostMessage"),
    /** Our team ended an open request because the renter's or the host's account was terminated. */
    BOOKING_REQUEST_ENDED_BY_SUPPORT_RENTER("booking-request-ended-by-support-renter", "carName", "startDate",
            "endDate"),
    BOOKING_REQUEST_ENDED_BY_SUPPORT_HOST("booking-request-ended-by-support-host", "carName", "startDate", "endDate"),
    BOOKING_DATES_TAKEN_RENTER("booking-dates-taken-renter", "carName", "startDate", "endDate"),
    BOOKING_REQUEST_EXPIRED_RENTER("booking-request-expired-renter", "carName", "startDate", "endDate"),
    BOOKING_REQUEST_EXPIRED_HOST("booking-request-expired-host", "carName", "startDate", "endDate"),
    BOOKING_CANCELLED("booking-cancelled", "bookingId", "startDate", "endDate", "cancelledBy"),
    /** Our support team cancelled the trip (support v6): one wording for each side. */
    BOOKING_CANCELLED_BY_SUPPORT_RENTER("booking-cancelled-by-support-renter", "carName", "startDate", "endDate",
            "reason", "supportMessage"),
    BOOKING_CANCELLED_BY_SUPPORT_HOST("booking-cancelled-by-support-host", "carName", "startDate", "endDate",
            "reason", "supportMessage"),
    BOOKING_CANCELLED_BY_HOST_RENTER("booking-cancelled-by-host-renter", "carName", "startDate", "endDate", "reason",
            "hostMessage"),
    BOOKING_COMPLETED("booking-completed", "bookingId"),
    TRIP_STARTED_HOST("trip-started-host", "bookingId", "carName", "endDate"),
    BOOKING_COMPLETED_HOST("booking-completed-host", "bookingId", "carName"),
    /** The day before the pick-up ({@code cityLine} is " in <city>" or empty). */
    PICK_UP_REMINDER_RENTER("pick-up-reminder-renter", "bookingId", "carName", "startDate", "cityLine"),
    /** The day before the return. */
    RETURN_REMINDER_RENTER("return-reminder-renter", "bookingId", "carName", "endDate"),
    /** The renter asks to return the car before the booked return day ({@code renterMessage} is empty or a quote). */
    EARLY_RETURN_REQUESTED_HOST("early-return-requested-host", "bookingId", "renterFirstName", "carName",
            "returnDate", "bookedReturnDate", "renterMessage"),
    /**
     * The host accepted the early return; the refund follows once the car is back ({@code refundLine} and
     * {@code hostMessage} are empty or a sentence).
     */
    EARLY_RETURN_ACCEPTED_RENTER("early-return-accepted-renter", "bookingId", "carName", "returnDate", "refundLine",
            "hostMessage"),
    /** The host keeps the booked return day. */
    EARLY_RETURN_DECLINED_RENTER("early-return-declined-renter", "bookingId", "carName", "returnDate",
            "bookedReturnDate", "hostMessage"),
    /** The agreed early return day passed with the trip under way: no refund, the booked return day stands. */
    EARLY_RETURN_MISSED_RENTER("early-return-missed-renter", "bookingId", "carName", "returnDate",
            "bookedReturnDate"),
    /** The renter reviewed the trip; the host hasn't yet: write yours to read theirs (Reviews). */
    REVIEW_WAITING_HOST("review-waiting-host", "bookingId", "renterName", "carName", "closesAt"),
    /** The host reviewed the renter; the renter hasn't yet: write yours to read theirs (Reviews). */
    REVIEW_WAITING_RENTER("review-waiting-renter", "bookingId", "hostName", "carName", "closesAt"),
    /** The trip's reviews are published and the renter reviewed the host's car. */
    REVIEWS_PUBLISHED_HOST("reviews-published-host", "bookingId", "carName"),
    /** The trip's reviews are published and the host reviewed the renter. */
    REVIEWS_PUBLISHED_RENTER("reviews-published-renter", "bookingId", "carName"),
    /** A host filed a damage claim about the renter's trip: accept or dispute it before {@code answerDueAt}. */
    DAMAGE_CLAIM_FILED_RENTER("damage-claim-filed-renter", "carName", "hostName", "claimedAmount", "answerDueAt",
            "claimPath"),
    /** The renter accepted or disputed the host's claim, or didn't answer in time. */
    DAMAGE_CLAIM_ANSWERED_HOST("damage-claim-answered-host", "carName", "answerHeadline", "answerLine", "claimPath"),
    /** Our team decided a disputed claim: one wording for each side. */
    DAMAGE_CLAIM_DECIDED_HOST("damage-claim-decided-host", "carName", "renterName", "outcomeLine", "reason", "note",
            "claimPath"),
    DAMAGE_CLAIM_DECIDED_RENTER("damage-claim-decided-renter", "carName", "outcomeLine", "reason", "note",
            "settlementLine", "claimPath"),
    /** The host withdrew the claim before a decision. */
    DAMAGE_CLAIM_WITHDRAWN_RENTER("damage-claim-withdrawn-renter", "carName", "claimPath"),
    /** Claims v3: the renter still owes a claim; pay by {@code payBy} or the trip's card is charged. */
    CLAIM_PAYMENT_REMINDER_RENTER("claim-payment-reminder-renter", "carName", "amount", "payBy", "autoChargeLine",
            "paymentPath"),
    /** Claims v3: the claim is overdue: no new trips until it is paid. */
    CLAIM_PAYMENT_OVERDUE_RENTER("claim-payment-overdue-renter", "carName", "amount", "autoChargeLine",
            "paymentPath"),
    /** Claims v3: the automatic charge failed (bank wants confirmation, card refused, no card). */
    CLAIM_AUTO_CHARGE_FAILED_RENTER("claim-auto-charge-failed-renter", "carName", "amount", "reason",
            "nextTryLine", "paymentPath"),
    /** Claims v3: the renter's card was charged automatically for the claim (their receipt). */
    CLAIM_AUTO_CHARGED_RENTER("claim-auto-charged-renter", "carName", "amount", "paymentPath"),
    /** Claims v3: the renter didn't pay, so our protection fund paid the host. */
    CLAIM_COVERED_HOST("claim-covered-host", "carName", "amount", "claimPath"),
    /** Security deposit v1: the deposit was put on hold on the renter's card before the trip. */
    DEPOSIT_HELD_RENTER("deposit-held-renter", "carName", "amount", "cardLast4", "releaseAfter", "bookingId"),
    /** Security deposit v1: the hold couldn't be renewed before it runs out; the renter renews it on the trip page. */
    DEPOSIT_RENEWAL_FAILED_RENTER("deposit-renewal-failed-renter", "carName", "amount", "reason", "holdUntil",
            "bookingId"),
    /** Security deposit v1: the hold was released (no claim, claim closed, booking cancelled), or the rest refunded. */
    DEPOSIT_RELEASED_RENTER("deposit-released-renter", "carName", "releaseLine", "bookingId"),
    /** Security deposit v1: the host filed a damage claim, so the hold stays until it is settled. */
    DEPOSIT_KEPT_FOR_CLAIM_RENTER("deposit-kept-for-claim-renter", "carName", "amount", "claimId"),
    /** Security deposit v1: the deposit paid the damage claim, all or part of it. */
    DEPOSIT_APPLIED_RENTER("deposit-applied-renter", "carName", "appliedLine", "remainderLine"),
    /** Extra mileage v1: the trip went over its km allowance and the renter pays it on the trip page. */
    MILEAGE_DUE_RENTER("mileage-due-renter", "carName", "extraKm", "includedKm", "drivenKm", "feePerKm", "amount",
            "disputeUntil", "bookingId"),
    /** Extra mileage v1: the extra km were paid (charged automatically or on the trip page): the renter's receipt. */
    MILEAGE_CHARGED_RENTER("mileage-charged-renter", "carName", "extraKm", "amount", "chargeLine", "bookingId"),
    /** Extra mileage v1: the automatic charge didn't work; the renter pays on the trip page. */
    MILEAGE_CHARGE_FAILED_RENTER("mileage-charge-failed-renter", "carName", "extraKm", "amount", "reason",
            "bookingId"),
    /** Extra mileage v1: the renter paid for the extra km; the host earns it. */
    MILEAGE_CHARGED_HOST("mileage-charged-host", "carName", "extraKm", "amount", "bookingId"),
    /** Extra mileage v1: the renter disputes the extra km charge; our team decides. */
    MILEAGE_DISPUTED_HOST("mileage-disputed-host", "carName", "extraKm", "amount", "bookingId"),
    /** Extra mileage v1: our team decided the renter's dispute. */
    MILEAGE_DISPUTE_DECIDED_RENTER("mileage-dispute-decided-renter", "carName", "outcomeLine", "noteLine",
            "bookingId"),
    /** Extra mileage v1: our team decided the renter's dispute (the host's copy). */
    MILEAGE_DISPUTE_DECIDED_HOST("mileage-dispute-decided-host", "carName", "outcomeLine", "noteLine", "bookingId"),
    /** The requester's case reached support ({@code casePath}: the case page of the renter's or host's app). */
    SUPPORT_CASE_RECEIVED("support-case-received", "subject", "casePath"),
    /** An agent answered in the case thread. */
    SUPPORT_REPLY("support-reply", "subject", "agentName", "casePath"),
    /** The case was solved by support (or after no answer); invites a rating, the case reopens on a reply. */
    SUPPORT_CASE_SOLVED("support-case-solved", "subject", "casePath"),
    /** To the support team's inbox ({@code app.notifications.support-alerts-to}): an urgent case was opened. */
    SUPPORT_URGENT_ALERT("support-urgent-alert", "subject", "topic", "requesterKind", "staffCaseUrl"),
    /** To the assignee, or the team's inbox while nobody has the case: an urgent or high case's reply is late. */
    SUPPORT_REPLY_OVERDUE("support-reply-overdue", "subject", "priority", "dueAt", "staffCaseUrl");

    private final String file;
    private final Set<String> placeholders;

    EmailTemplate(String file, String... placeholders) {
        this.file = file;
        this.placeholders = Set.of(placeholders);
    }

    /** Classpath location of the template. */
    public String resource() {
        return "notifications/email/" + file + ".txt";
    }

    /** What the email is about: decides whether the recipient's email preferences may hold it back. */
    public EmailCategory category() {
        return switch (this) {
            case WELCOME_RENTER, WELCOME_HOST, HOST_ACTIVATED, DRIVER_LICENSE_VERIFIED, LICENSE_CHECK_RETRY,
                 ACCOUNT_SUSPENDED, ACCOUNT_TERMINATED, ACCOUNT_REINSTATED, LISTING_REMOVED, LISTING_RESTORED,
                 EMAIL_CHANGE_VERIFY, EMAIL_CHANGE_REQUESTED_NOTICE, EMAIL_CHANGED_NOTICE,
                 PASSWORD_CHANGED, SUPPORT_CASE_RECEIVED, SUPPORT_REPLY, SUPPORT_CASE_SOLVED,
                 SUPPORT_URGENT_ALERT, SUPPORT_REPLY_OVERDUE, DAMAGE_CLAIM_FILED_RENTER, DAMAGE_CLAIM_ANSWERED_HOST,
                 DAMAGE_CLAIM_DECIDED_HOST, DAMAGE_CLAIM_DECIDED_RENTER, DAMAGE_CLAIM_WITHDRAWN_RENTER,
                 CLAIM_PAYMENT_REMINDER_RENTER, CLAIM_PAYMENT_OVERDUE_RENTER, CLAIM_AUTO_CHARGE_FAILED_RENTER,
                 CLAIM_AUTO_CHARGED_RENTER, CLAIM_COVERED_HOST, DEPOSIT_HELD_RENTER, DEPOSIT_RENEWAL_FAILED_RENTER,
                 DEPOSIT_RELEASED_RENTER, DEPOSIT_KEPT_FOR_CLAIM_RENTER, DEPOSIT_APPLIED_RENTER,
                 MILEAGE_DUE_RENTER, MILEAGE_CHARGED_RENTER, MILEAGE_CHARGE_FAILED_RENTER, MILEAGE_CHARGED_HOST,
                 MILEAGE_DISPUTED_HOST, MILEAGE_DISPUTE_DECIDED_RENTER, MILEAGE_DISPUTE_DECIDED_HOST ->
                    EmailCategory.ACCOUNT;
            default -> EmailCategory.TRIP_UPDATES;
        };
    }

    /** The values the model must contain (besides {@code appUrl}). */
    public Set<String> placeholders() {
        return placeholders;
    }
}
