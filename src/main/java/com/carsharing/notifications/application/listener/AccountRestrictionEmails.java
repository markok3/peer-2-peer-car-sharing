package com.carsharing.notifications.application.listener;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * The model of the statement-of-reasons emails (support v6): the reason code in plain words, staff's statement, until
 * when the account may appeal and where. Events from before v6 carry none of it; the email then says so plainly.
 */
final class AccountRestrictionEmails {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private AccountRestrictionEmails() {
    }

    static Map<String, String> model(String reason, String statement, Instant appealUntil, String appealPath,
                                     ZoneId zone) {
        return Map.of(
                "reason", reasonInWords(reason),
                "statement", Objects.requireNonNullElse(statement, "Our support team can tell you more."),
                "appealUntil", Objects.isNull(appealUntil) ? "six months from today"
                        : DAY.format(appealUntil.atZone(zone)),
                "appealPath", appealPath);
    }

    static String note(String note) {
        return Objects.isNull(note) || note.isBlank() ? "" : "\n" + note + "\n";
    }

    private static String reasonInWords(String reason) {
        if (Objects.isNull(reason)) {
            return "a breach of our terms";
        }
        return switch (reason) {
            case "FRAUD" -> "suspected fraud";
            case "SAFETY" -> "a safety concern";
            case "POLICY_BREACH" -> "a breach of our policies";
            case "PAYMENT_ABUSE" -> "misuse of payments";
            case "FALSE_IDENTITY" -> "false or someone else's identity details";
            case "UNPAID_CLAIM" -> "a damage claim you left unpaid";
            default -> "another breach of our terms";
        };
    }
}
