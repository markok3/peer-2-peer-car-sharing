package com.carsharing.renters.domain.model;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;

/**
 * A new email the renter asked for and has not confirmed yet. Only the SHA-256 hash of the confirmation token is kept:
 * the token itself travels only in the link emailed to the new address. One at a time; a new request replaces it.
 *
 * @param newEmail  the address to switch to once confirmed
 * @param tokenHash SHA-256 of the confirmation token, hex
 * @param expiresAt after this the link no longer works ({@link #VALID_FOR} after the request)
 */
@Embeddable
public record PendingEmailChange(String newEmail, String tokenHash, Instant expiresAt) {

    /** How long a confirmation link works. */
    public static final Duration VALID_FOR = Duration.ofHours(24);

    public PendingEmailChange {
        newEmail = new Email(newEmail).value();
        tokenHash = Guard.notBlank(tokenHash, "tokenHash");
        Guard.notNull(expiresAt, "expiresAt");
    }

    /** A change to {@code newEmail}, confirmed with {@code token} until {@link #VALID_FOR} from now. */
    public static PendingEmailChange issue(Email newEmail, String token, Instant now) {
        return new PendingEmailChange(Guard.notNull(newEmail, "newEmail").value(), hash(Guard.notBlank(token, "token")),
                now.plus(VALID_FOR));
    }

    public Email email() {
        return new Email(newEmail);
    }

    /** Whether the token is the one this change was issued with (compared in constant time). */
    boolean isConfirmedBy(String token) {
        return MessageDigest.isEqual(tokenHash.getBytes(StandardCharsets.US_ASCII),
                hash(token).getBytes(StandardCharsets.US_ASCII));
    }

    boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
