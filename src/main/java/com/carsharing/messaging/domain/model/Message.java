package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.enums.SenderRole;
import com.carsharing.messaging.domain.event.MessageReactionChanged;
import com.carsharing.messaging.domain.exception.MessageNotFoundException;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.type.SqlTypes;

/**
 * Aggregate root: one message of a conversation, a participant's text or a system notice about a booking. Created
 * only by {@link Conversation} ({@code post}, {@code recordBookingNews}), which numbers it. The text never changes.
 * <p>
 * Rules: only the conversation's participants react; each has at most one reaction on a message (a new one replaces
 * theirs); system notices take no reactions. Each side reads a notice in its own wording.
 * <p>
 * Also the persisted model (table {@code messaging.messages}).
 */
@Entity
@Table(name = "messages", schema = "messaging")
@Audited
@AuditTable(value = "messages_aud", schema = "messaging")
@SQLDelete(sql = "UPDATE messaging.messages SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Message extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private MessageId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "conversation_id"))
    private ConversationId conversationId;

    /** 1, 2, 3... inside the conversation. */
    private long sequence;

    @Enumerated(EnumType.STRING)
    private SenderRole senderRole;

    /** The writer's account id; {@code null} for system notices. */
    private UUID senderId;

    /** A participant's text; {@code null} for system notices. */
    private String text;

    @Enumerated(EnumType.STRING)
    private NoticeKind noticeKind;

    private String noticeForRenter;

    private String noticeForHost;

    /** The booking a notice is about. */
    private UUID bookingId;

    /** Booking's event a notice came from (unique), so a redelivered event never posts it twice. */
    private UUID sourceEventId;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<Reaction> reactions = new ArrayList<>();

    private Instant sentAt;

    private Message(MessageId id, ConversationId conversationId, long sequence, SenderRole senderRole, Instant sentAt) {
        this.id = Guard.notNull(id, "id");
        this.conversationId = Guard.notNull(conversationId, "conversationId");
        Guard.isTrue(sequence > 0, "A message's sequence starts at 1");
        this.sequence = sequence;
        this.senderRole = Guard.notNull(senderRole, "senderRole");
        this.sentAt = Guard.notNull(sentAt, "sentAt");
    }

    static Message text(MessageId id, ConversationId conversationId, long sequence, SenderRole senderRole,
                        UUID senderId, String text, Instant sentAt) {
        Guard.isTrue(senderRole != SenderRole.SYSTEM, "A participant writes a text message");
        Message message = new Message(id, conversationId, sequence, senderRole, sentAt);
        message.senderId = Guard.notNull(senderId, "senderId");
        message.text = Guard.notBlank(text, "text");
        return message;
    }

    static Message notice(MessageId id, ConversationId conversationId, long sequence, SystemNotice notice,
                          UUID bookingId, UUID sourceEventId, Instant sentAt) {
        Message message = new Message(id, conversationId, sequence, SenderRole.SYSTEM, sentAt);
        message.noticeKind = notice.kind();
        message.noticeForRenter = notice.forRenter();
        message.noticeForHost = notice.forHost();
        message.bookingId = bookingId;
        message.sourceEventId = Guard.notNull(sourceEventId, "sourceEventId");
        return message;
    }

    /** A participant of {@code conversation} puts {@code emoji} on this message, replacing their earlier reaction. */
    public void react(Conversation conversation, Actor actor, String emoji, Instant now) {
        ensureIn(conversation);
        conversation.ensureParticipant(actor);
        if (isNotice()) {
            throw new BusinessRuleViolationException("System notices can't be reacted to");
        }
        Reaction reaction = Reaction.of(actor.role(), emoji);
        List<Reaction> updated = withoutReactionOf(actor.role());
        updated.add(reaction);
        this.reactions = updated;
        registerEvent(MessageReactionChanged.of(conversationId.value(), id.value(), now));
    }

    /** The participant takes their reaction back; nothing happens if they had none. */
    public void removeReaction(Conversation conversation, Actor actor, Instant now) {
        ensureIn(conversation);
        conversation.ensureParticipant(actor);
        List<Reaction> updated = withoutReactionOf(actor.role());
        if (updated.size() != reactions.size()) {
            this.reactions = updated;
            registerEvent(MessageReactionChanged.of(conversationId.value(), id.value(), now));
        }
    }

    public boolean isNotice() {
        return senderRole == SenderRole.SYSTEM;
    }

    /** What the given side reads: the text, or the notice in its own wording. */
    public String textFor(ParticipantRole viewer) {
        if (!isNotice()) {
            return text;
        }
        return viewer == ParticipantRole.RENTER ? noticeForRenter : noticeForHost;
    }

    public List<Reaction> getReactions() {
        return List.copyOf(Objects.requireNonNullElse(reactions, List.of()));
    }

    private void ensureIn(Conversation conversation) {
        if (!conversationId.equals(conversation.getId())) {
            throw new MessageNotFoundException(id);
        }
    }

    private List<Reaction> withoutReactionOf(ParticipantRole role) {
        List<Reaction> others = new ArrayList<>(getReactions());
        others.removeIf(reaction -> reaction.by(role));
        return others;
    }
}
