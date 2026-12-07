package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import java.util.List;

/**
 * One participant's emoji on a message. A participant has at most one reaction per message. Only the
 * {@link #ALLOWED} emojis can be used. Stored in the message's JSONB {@code reactions}.
 */
public record Reaction(ParticipantRole role, String emoji) {

    /** The reactions offered in the chat. */
    public static final List<String> ALLOWED = List.of("👍", "❤️", "😂", "😮", "😢", "🙏");

    public Reaction {
        Guard.notNull(role, "role");
        Guard.notBlank(emoji, "emoji");
    }

    /**
     * A new reaction: only the offered emojis. (Stored reactions load through the constructor, so reactions that
     * are no longer offered still show.)
     */
    public static Reaction of(ParticipantRole role, String emoji) {
        if (!ALLOWED.contains(emoji)) {
            throw new BusinessRuleViolationException("Pick one of these reactions: " + String.join(" ", ALLOWED));
        }
        return new Reaction(role, emoji);
    }

    public boolean by(ParticipantRole participant) {
        return role == participant;
    }
}
