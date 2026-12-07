package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.enums.SenderRole;
import com.carsharing.messaging.domain.event.MessagePhotosChanged;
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
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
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
 * Aggregate root: one message of a conversation, a participant's text and/or photos, or a system notice about a
 * booking. Created only by {@link Conversation} ({@code post}, {@code recordBookingNews}), which numbers it. The
 * text and the attached images never change. The message keeps only the images' ids; how each photo shows
 * (processing, ready with its URLs, rejected) is worked out whenever it is read ({@link #photosAsShown}) from
 * Messaging's copy of the images, so it is right whichever arrives first, the message or Media's answer.
 * <p>
 * Rules: only the conversation's participants react; each has at most one reaction on a message (a new one replaces
 * theirs); system notices take no reactions. Each side reads a notice in its own wording. A participant's message
 * has text or at least one photo, at most {@value #MAX_PHOTOS} photos, no image twice, and only images the sender
 * uploaded (docs/messaging/messaging-v2-photos-and-live-new-chats.md).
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

    public static final int MAX_PHOTOS = 10;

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

    /** A participant's text; {@code null} for system notices and messages with photos only. */
    private String text;

    /** The ids of the sender's photos (Media images), in the order they were attached. */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<UUID> photoIds = new ArrayList<>();

    /**
     * Posted with a photo Messaging had no answer from Media about yet; cleared by {@link #photosKnown} once it has
     * one for every photo. Only a hint for finding messages to push again when an answer arrives, never what a photo
     * shows.
     */
    private boolean awaitingPhotos;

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

    static Message written(MessageId id, ConversationId conversationId, long sequence, Actor sender, String text,
                           List<ImageId> photoIds, boolean awaitingPhotos, Instant sentAt) {
        Guard.notNull(sender, "sender");
        Guard.isTrue(Objects.nonNull(text) || !photoIds.isEmpty(), "A message has text or photos");
        Message message = new Message(id, conversationId, sequence, SenderRole.of(sender.role()), sentAt);
        message.senderId = sender.accountId();
        message.text = text;
        message.photoIds = photoIds.stream().map(ImageId::value).toList();
        message.awaitingPhotos = awaitingPhotos;
        return message;
    }

    /**
     * The photos a sender attaches: at most {@value #MAX_PHOTOS}, each image once, and only the sender's own. An image
     * Messaging already knows ({@code knownImages}) must be the sender's; one it has not heard about yet is accepted
     * and shows only if it turns out to be the sender's ({@link #photosAsShown}).
     *
     * @return the image ids, in order
     */
    static List<ImageId> photosOf(Actor sender, List<ImageId> imageIds, Collection<ParticipantImage> knownImages) {
        List<ImageId> ids = Objects.requireNonNullElse(imageIds, List.of());
        if (ids.size() > MAX_PHOTOS) {
            throw new BusinessRuleViolationException("A message has at most %d photos".formatted(MAX_PHOTOS));
        }
        if (new HashSet<>(ids).size() != ids.size()) {
            throw new BusinessRuleViolationException("The same photo is attached twice");
        }
        knownImages.stream()
                .filter(image -> ids.contains(image.getId()) && !image.uploadedBy(sender))
                .findFirst()
                .ifPresent(image -> {
                    throw new BusinessRuleViolationException(
                            "Photo %s was uploaded by someone else".formatted(image.getId().value()));
                });
        return ids;
    }

    /** Whether Messaging has no answer from Media yet about some of {@code imageIds}. */
    static boolean anyUnknown(List<ImageId> imageIds, Collection<ParticipantImage> knownImages) {
        return imageIds.stream().anyMatch(imageId -> find(knownImages, imageId).isEmpty());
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

    /**
     * How the photos show right now, in order, from Messaging's copy of the images ({@code images}: any superset of
     * this message's): ready with its URLs, rejected (Media refused it, or it is not the sender's own image) or still
     * processing (no answer from Media yet).
     */
    public List<ShownPhoto> photosAsShown(Collection<ParticipantImage> images) {
        return getPhotoIds().stream().map(imageId -> find(images, imageId)
                .map(image -> image.isRejected() || !image.uploadedBy(sender())
                        ? ShownPhoto.rejected(imageId)
                        : ShownPhoto.ready(image))
                .orElseGet(() -> ShownPhoto.processing(imageId))).toList();
    }

    /**
     * Media's answer about one of its images reached Messaging ({@code images}: what Messaging knows of this
     * message's images now). Both sides are told again; the message stops waiting once every image is known.
     */
    public void photosKnown(Collection<ParticipantImage> images, Instant now) {
        this.awaitingPhotos = anyUnknown(getPhotoIds(), images);
        registerEvent(MessagePhotosChanged.of(conversationId.value(), id.value(), now));
    }

    public boolean hasPhoto(ImageId imageId) {
        return getPhotoIds().contains(imageId);
    }

    public List<ImageId> getPhotoIds() {
        return Objects.requireNonNullElse(photoIds, List.<UUID>of()).stream().map(ImageId::new).toList();
    }

    public boolean isNotice() {
        return senderRole == SenderRole.SYSTEM;
    }

    /** What the given side reads: the text, or the notice in its own wording. */
    public String textFor(ParticipantRole viewer) {
        if (!isNotice()) {
            return Objects.requireNonNullElse(text, "");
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

    private Actor sender() {
        return new Actor(senderRole.participant(), senderId);
    }

    private static Optional<ParticipantImage> find(Collection<ParticipantImage> images, ImageId imageId) {
        return images.stream().filter(image -> image.getId().equals(imageId)).findFirst();
    }

    private List<Reaction> withoutReactionOf(ParticipantRole role) {
        List<Reaction> others = new ArrayList<>(getReactions());
        others.removeIf(reaction -> reaction.by(role));
        return others;
    }
}
