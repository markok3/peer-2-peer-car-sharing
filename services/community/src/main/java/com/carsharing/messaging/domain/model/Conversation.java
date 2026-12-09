package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.enums.SenderRole;
import com.carsharing.messaging.domain.event.ConversationRead;
import com.carsharing.messaging.events.ConversationStarted;
import com.carsharing.messaging.events.MessageSent;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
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
import java.util.Comparator;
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
 * Aggregate root: the one conversation between a renter and a host. Opened by their first booking; every later
 * booking between them adds its notices here.
 * <p>
 * Rules: only its two participants read it, write in it, react and move their read markers. It numbers its messages
 * 1, 2, 3... ({@link #lastSequence}), which is the history's cursor and what read markers point at. A message has
 * text (1 to {@value #MAX_TEXT} characters), photos or both. Writing a message means the writer has seen everything up to it. A read marker
 * only moves forward and never past the last message. A participant's unread count is the messages after their
 * read marker. Messages are their own aggregate ({@link Message}); the conversation creates them, so posting saves
 * both (documented exception, like {@code BookingServiceImpl.book}).
 * <p>
 * Also the persisted model (table {@code messaging.conversations}).
 */
@Entity
@Table(name = "conversations", schema = "messaging")
@Audited
@AuditTable(value = "conversations_aud", schema = "messaging")
@SQLDelete(sql = "UPDATE messaging.conversations SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Conversation extends BaseAggregateRoot {

    public static final int MAX_TEXT = 2000;
    public static final int MAX_PREVIEW = 200;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ConversationId id;

    @Embedded
    @AttributeOverride(name = "accountId", column = @Column(name = "renter_id"))
    @AttributeOverride(name = "displayName", column = @Column(name = "renter_name"))
    @AttributeOverride(name = "lastReadSequence", column = @Column(name = "renter_last_read_seq"))
    @AttributeOverride(name = "lastReadAt", column = @Column(name = "renter_last_read_at"))
    private Participant renter;

    @Embedded
    @AttributeOverride(name = "accountId", column = @Column(name = "host_id"))
    @AttributeOverride(name = "displayName", column = @Column(name = "host_name"))
    @AttributeOverride(name = "lastReadSequence", column = @Column(name = "host_last_read_seq"))
    @AttributeOverride(name = "lastReadAt", column = @Column(name = "host_last_read_at"))
    private Participant host;

    /** The sequence of the newest message; 0 while there is none. */
    private long lastSequence;

    /** The inbox line: the newest text, or a notice's summary. */
    private String lastMessagePreview;

    @Enumerated(EnumType.STRING)
    private SenderRole lastMessageSender;

    /** When the newest message was written (when the conversation started, before that): the inbox's order. */
    private Instant lastActivityAt;

    /** The bookings between the two, as Booking's events described them (local copy). */
    @JdbcTypeCode(SqlTypes.JSON)
    private List<TripReference> trips = new ArrayList<>();

    private Instant startedAt;

    private Conversation(ConversationId id, Participant renter, Participant host, Instant startedAt) {
        this.id = Guard.notNull(id, "id");
        this.renter = Guard.notNull(renter, "renter");
        this.host = Guard.notNull(host, "host");
        this.startedAt = Guard.notNull(startedAt, "startedAt");
        this.lastActivityAt = startedAt;
        this.lastSequence = 0;
    }

    /** Opens the conversation of a renter and a host. */
    public static Conversation start(ConversationId id, Participant renter, Participant host, Instant now) {
        Conversation conversation = new Conversation(id, renter, host, now);
        conversation.registerEvent(ConversationStarted.of(id.value(), renter.accountId(), host.accountId(), now));
        return conversation;
    }

    /**
     * A participant writes a message: text (1 to {@value #MAX_TEXT} characters), photos (see
     * {@link Message#photosOf}) or both. Returns the new message, numbered after the newest one; the writer's read
     * marker moves to it.
     *
     * @param photoIds    the images to attach, in order; may be empty
     * @param knownImages the participants' images Messaging already knows among {@code photoIds}
     */
    public Message post(MessageId messageId, Actor sender, String text, List<ImageId> photoIds,
                        Collection<ParticipantImage> knownImages, Instant now) {
        ensureParticipant(sender);
        List<ImageId> photos = Message.photosOf(sender, photoIds, knownImages);
        String body = Objects.isNull(text) || text.isBlank() ? null : text.strip();
        if (Objects.isNull(body) && photos.isEmpty()) {
            throw new BusinessRuleViolationException("Write a message or attach a photo");
        }
        if (Objects.nonNull(body) && body.length() > MAX_TEXT) {
            throw new BusinessRuleViolationException("A message is at most %d characters".formatted(MAX_TEXT));
        }
        long sequence = next(SenderRole.of(sender.role()), preview(body, photos.size()), now);
        markReadBy(sender.role(), sequence, now);
        registerEvent(MessageSent.of(id.value(), messageId.value(), sequence, sender.role().name(),
                sender.accountId(), renter.accountId(), host.accountId(), now));
        return Message.written(messageId, id, sequence, sender, body, photos, Message.anyUnknown(photos, knownImages),
                now);
    }

    /**
     * Something happened to one of their bookings ({@code news}): the trip reference is updated and a system notice
     * is posted to both sides. {@code sourceEventId} is Booking's event, so the same news is never posted twice
     * (the application service checks it before calling).
     *
     * @param detail the decline reason or the cancelling party, see {@link SystemNotice#about}
     */
    public Message recordBookingNews(MessageId messageId, NoticeKind kind, TripReference news, String detail,
                                     UUID sourceEventId, Instant now) {
        Guard.notNull(kind, "kind");
        Guard.notNull(sourceEventId, "sourceEventId");
        TripReference trip = recordTrip(news);
        SystemNotice notice = SystemNotice.about(kind, renter.displayName(), host.displayName(), trip, detail);
        long sequence = next(SenderRole.SYSTEM, notice.summary(), now);
        registerEvent(MessageSent.of(id.value(), messageId.value(), sequence, SenderRole.SYSTEM.name(), null,
                renter.accountId(), host.accountId(), now));
        return Message.notice(messageId, id, sequence, notice, trip.bookingId(), sourceEventId, now);
    }

    /**
     * The participant has seen the messages up to {@code upToSequence}. A marker never moves backwards and never
     * past the newest message; returns whether it moved.
     */
    public boolean markRead(Actor reader, long upToSequence, Instant now) {
        ensureParticipant(reader);
        Guard.isTrue(upToSequence >= 0, "The read marker cannot be negative");
        return markReadBy(reader.role(), Math.min(upToSequence, lastSequence), now);
    }

    /**
     * The participants' current names, as their accounts give them (a local copy refreshed with each booking);
     * an empty name keeps the one known.
     */
    public void knowParticipantsAs(Optional<String> renterName, Optional<String> hostName) {
        renterName.filter(name -> !name.isBlank()).ifPresent(name -> this.renter = renter.renamed(name));
        hostName.filter(name -> !name.isBlank()).ifPresent(name -> this.host = host.renamed(name));
    }

    /** Throws unless the actor is this conversation's renter or host. */
    public void ensureParticipant(Actor actor) {
        if (!includes(actor)) {
            throw new ForbiddenOperationException("You are not part of this conversation");
        }
    }

    public boolean includes(Actor actor) {
        return participant(actor.role()).isAccount(actor.accountId());
    }

    public Participant participant(ParticipantRole role) {
        return role == ParticipantRole.RENTER ? renter : host;
    }

    /** Messages after the participant's read marker. */
    public long unreadFor(ParticipantRole role) {
        return Math.max(0, lastSequence - participant(role).lastReadSequence());
    }

    /** The trip to show in the chat header: the one with the latest pick-up day. */
    public Optional<TripReference> latestTrip() {
        return trips.stream()
                .max(Comparator.comparing(trip -> Objects.requireNonNullElse(trip.startDate(), "")));
    }

    public List<TripReference> getTrips() {
        return List.copyOf(trips);
    }

    private TripReference recordTrip(TripReference news) {
        Guard.notNull(news, "trip");
        List<TripReference> updated = new ArrayList<>(trips);
        Optional<TripReference> known = updated.stream().filter(trip -> trip.isFor(news.bookingId())).findFirst();
        TripReference trip = known.map(existing -> TripReference.merge(existing, news)).orElse(news);
        known.ifPresent(updated::remove);
        updated.add(trip);
        this.trips = updated;
        return trip;
    }

    private long next(SenderRole sender, String preview, Instant now) {
        this.lastSequence = lastSequence + 1;
        this.lastMessagePreview = preview;
        this.lastMessageSender = sender;
        this.lastActivityAt = now;
        return lastSequence;
    }

    private boolean markReadBy(ParticipantRole role, long sequence, Instant now) {
        Participant before = participant(role);
        Participant after = before.readUpTo(sequence, now);
        if (after == before) {
            return false;
        }
        if (role == ParticipantRole.RENTER) {
            this.renter = after;
        } else {
            this.host = after;
        }
        registerEvent(ConversationRead.of(id.value(), role.name(), after.lastReadSequence(), renter.accountId(),
                host.accountId(), now));
        return true;
    }

    /** The inbox line of a participant's message: its text, or what it shows when it has photos only. */
    private static String preview(String text, int photoCount) {
        if (Objects.isNull(text)) {
            return photoCount == 1 ? "📷 Photo" : "📷 %d photos".formatted(photoCount);
        }
        return preview(text);
    }

    private static String preview(String text) {
        String line = text.replaceAll("\\s+", " ").strip();
        return line.length() <= MAX_PREVIEW ? line : line.substring(0, MAX_PREVIEW - 1) + "…";
    }
}
