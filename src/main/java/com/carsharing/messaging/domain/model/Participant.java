package com.carsharing.messaging.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.UUID;

/**
 * One side of a conversation: the account, the name the other side sees (a local copy, "Ana P.") and the read
 * marker, the highest message sequence this participant has seen. Embedded twice in {@link Conversation}
 * ({@code renter_*}, {@code host_*} columns).
 *
 * @param lastReadSequence 0 until the participant reads anything; never moves backwards
 * @param lastReadAt       when the read marker last moved; {@code null} before
 */
@Embeddable
public record Participant(UUID accountId, String displayName, long lastReadSequence, Instant lastReadAt) {

    public static final int MAX_NAME = 120;

    public Participant {
        Guard.notNull(accountId, "accountId");
        displayName = Guard.notBlank(displayName, "displayName");
        Guard.isTrue(displayName.length() <= MAX_NAME, "A participant's name is at most %d characters".formatted(MAX_NAME));
        Guard.isTrue(lastReadSequence >= 0, "The read marker cannot be negative");
    }

    public static Participant joining(UUID accountId, String displayName) {
        return new Participant(accountId, displayName, 0, null);
    }

    /** The participant has seen everything up to {@code sequence}; a lower or equal sequence changes nothing. */
    public Participant readUpTo(long sequence, Instant at) {
        return sequence <= lastReadSequence ? this : new Participant(accountId, displayName, sequence, at);
    }

    public Participant renamed(String name) {
        return name.equals(displayName) ? this : new Participant(accountId, name, lastReadSequence, lastReadAt);
    }

    public boolean isAccount(UUID id) {
        return accountId.equals(id);
    }
}
