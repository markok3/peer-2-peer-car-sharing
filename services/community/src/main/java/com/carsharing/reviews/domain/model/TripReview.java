package com.carsharing.reviews.domain.model;

import com.carsharing.reviews.domain.enums.Party;
import com.carsharing.reviews.domain.enums.RemovalReason;
import com.carsharing.reviews.domain.enums.TripReviewStatus;
import com.carsharing.reviews.events.CarReviewRemoved;
import com.carsharing.reviews.events.CarReviewSubmitted;
import com.carsharing.reviews.events.RenterReviewRemoved;
import com.carsharing.reviews.events.RenterReviewSubmitted;
import com.carsharing.reviews.events.TripReviewsPublished;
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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: the reviews of one trip, by both sides. Its id is the booking's id.
 * <p>
 * Both reviews live in one aggregate because the rule that matters most spans both: <b>double-blind</b>. Neither side
 * can read the other's review until both have written theirs or the review period ends, whichever comes first; then
 * both are published together and are final. Until then each side may change its own review.
 * <ul>
 *   <li>The renter reviews the car and its host ({@link CarReview}); the host reviews the renter ({@link RenterReview}).</li>
 *   <li>The period opens when the trip ends and closes {@code closesAt} (14 days later by default, no extensions).</li>
 *   <li>After publication the host may reply once, publicly, under the renter's review, within
 *       {@link #REPLY_WINDOW}.</li>
 *   <li>Staff may take a published review down with a reason ({@link Removal}); it stays stored but is no longer shown
 *       or counted. Never deleted.</li>
 * </ul>
 * {@code carReviewShown} and {@code renterReviewShown} say whether a review is public right now (published and not
 * removed); every rating and list reads only shown reviews. Also the persisted model (table
 * {@code reviews.trip_reviews}).
 */
@Entity
@Table(name = "trip_reviews", schema = "reviews")
@Audited
@AuditTable(value = "trip_reviews_aud", schema = "reviews")
@SQLDelete(sql = "UPDATE reviews.trip_reviews SET deleted = true, deleted_at = now() WHERE booking_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class TripReview extends BaseAggregateRoot {

    /** How long after publication the host may reply to the renter's review. */
    public static final Duration REPLY_WINDOW = Duration.ofDays(30);

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "booking_id"))
    private BookingId bookingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id"))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    /** The car as the renter booked it; {@code null} on old bookings. */
    private String carName;

    /** How the renter is shown as the author of their review ("Ana P."), copied when the period opened. */
    private String renterName;

    /** How the host is shown as the author of their review and reply (first name), copied when the period opened. */
    private String hostName;

    /** The day the trip ended; reviews say "Trip in December 2026". */
    private LocalDate tripEndedOn;

    @Enumerated(EnumType.STRING)
    private TripReviewStatus status;

    /** The end of the review period. */
    private Instant closesAt;

    /** When the reviews were published; {@code null} until then (and when the period closed without reviews). */
    private Instant publishedAt;

    @Embedded
    @AttributeOverride(name = "rating", column = @Column(name = "car_review_rating"))
    @AttributeOverride(name = "cleanliness", column = @Column(name = "car_review_cleanliness"))
    @AttributeOverride(name = "maintenance", column = @Column(name = "car_review_maintenance"))
    @AttributeOverride(name = "communication", column = @Column(name = "car_review_communication"))
    @AttributeOverride(name = "convenience", column = @Column(name = "car_review_convenience"))
    @AttributeOverride(name = "accuracy", column = @Column(name = "car_review_accuracy"))
    @AttributeOverride(name = "comment", column = @Column(name = "car_review_comment"))
    @AttributeOverride(name = "writtenAt", column = @Column(name = "car_review_written_at"))
    private CarReview carReview;

    @Embedded
    @AttributeOverride(name = "rating", column = @Column(name = "renter_review_rating"))
    @AttributeOverride(name = "communication", column = @Column(name = "renter_review_communication"))
    @AttributeOverride(name = "cleanliness", column = @Column(name = "renter_review_cleanliness"))
    @AttributeOverride(name = "rulesFollowed", column = @Column(name = "renter_review_rules_followed"))
    @AttributeOverride(name = "comment", column = @Column(name = "renter_review_comment"))
    @AttributeOverride(name = "writtenAt", column = @Column(name = "renter_review_written_at"))
    private RenterReview renterReview;

    /** The host's reply under the renter's review. */
    @Embedded
    @AttributeOverride(name = "text", column = @Column(name = "host_reply_text"))
    @AttributeOverride(name = "repliedAt", column = @Column(name = "host_reply_replied_at"))
    private Reply hostReply;

    @Embedded
    @AttributeOverride(name = "reason", column = @Column(name = "car_review_removal_reason"))
    @AttributeOverride(name = "note", column = @Column(name = "car_review_removal_note"))
    @AttributeOverride(name = "removedAt", column = @Column(name = "car_review_removed_at"))
    private Removal carReviewRemoval;

    @Embedded
    @AttributeOverride(name = "reason", column = @Column(name = "renter_review_removal_reason"))
    @AttributeOverride(name = "note", column = @Column(name = "renter_review_removal_note"))
    @AttributeOverride(name = "removedAt", column = @Column(name = "renter_review_removed_at"))
    private Removal renterReviewRemoval;

    /** The renter's review is public right now: published and not removed. */
    private boolean carReviewShown;

    /** The host's review is visible right now (to the renter and their hosts): published and not removed. */
    private boolean renterReviewShown;

    private TripReview(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId, String carName,
                       String renterName, String hostName, LocalDate tripEndedOn, Instant closesAt) {
        this.bookingId = Guard.notNull(bookingId, "bookingId");
        this.listingId = Guard.notNull(listingId, "listingId");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.carName = carName;
        this.renterName = Guard.notBlank(renterName, "renterName");
        this.hostName = Guard.notBlank(hostName, "hostName");
        this.tripEndedOn = Guard.notNull(tripEndedOn, "tripEndedOn");
        this.closesAt = Guard.notNull(closesAt, "closesAt");
        this.status = TripReviewStatus.OPEN;
    }

    /** The trip ended: its review period opens and runs until {@code closesAt}. */
    public static TripReview open(BookingId bookingId, ListingId listingId, RenterId renterId, HostId hostId,
                                  String carName, String renterName, String hostName, LocalDate tripEndedOn,
                                  Instant closesAt) {
        return new TripReview(bookingId, listingId, renterId, hostId, carName, renterName, hostName, tripEndedOn,
                closesAt);
    }

    @Override
    public BookingId getId() {
        return bookingId;
    }

    /** Throws unless the account is this trip's renter or host. */
    public void ensureParticipant(Party party, UUID accountId) {
        boolean participant = switch (party) {
            case RENTER -> renterId.value().equals(accountId);
            case HOST -> hostId.value().equals(accountId);
        };
        if (!participant) {
            throw new ForbiddenOperationException("Only the renter and the host of trip %s can see its reviews"
                    .formatted(bookingId));
        }
    }

    /**
     * The renter writes (or, while the period is open and nothing is published, rewrites) their review of the car and
     * host. When the host has already written theirs, both are published at once.
     */
    public void writeCarReview(RenterId author, CarReview review, Instant now) {
        if (!renterId.equals(author)) {
            throw new ForbiddenOperationException("Only the renter of trip %s can review the car".formatted(bookingId));
        }
        ensureOpen(now);
        boolean first = Objects.isNull(carReview);
        this.carReview = Guard.notNull(review, "review");
        if (first) {
            registerEvent(CarReviewSubmitted.of(bookingId.value(), listingId.value(), renterId.value(),
                    hostId.value(), carName, renterName, closesAt, hasWritten(Party.HOST)));
        }
        if (hasWritten(Party.HOST)) {
            publish(now);
        }
    }

    /**
     * The host writes (or rewrites, until published) their review of the renter. When the renter has already written
     * theirs, both are published at once.
     */
    public void writeRenterReview(HostId author, RenterReview review, Instant now) {
        if (!hostId.equals(author)) {
            throw new ForbiddenOperationException("Only the host of trip %s can review the renter"
                    .formatted(bookingId));
        }
        ensureOpen(now);
        boolean first = Objects.isNull(renterReview);
        this.renterReview = Guard.notNull(review, "review");
        if (first) {
            registerEvent(RenterReviewSubmitted.of(bookingId.value(), listingId.value(), renterId.value(),
                    hostId.value(), carName, hostName, closesAt, hasWritten(Party.RENTER)));
        }
        if (hasWritten(Party.RENTER)) {
            publish(now);
        }
    }

    /** The review period is over: publish what was written. Nothing changes before {@code closesAt} or afterwards. */
    public void closePeriod(Instant now) {
        if (status == TripReviewStatus.OPEN && !now.isBefore(closesAt)) {
            publish(now);
        }
    }

    /** The host replies once, publicly, under the renter's published review, within {@link #REPLY_WINDOW}. */
    public void replyToCarReview(HostId author, String text, Instant now) {
        if (!hostId.equals(author)) {
            throw new ForbiddenOperationException("Only the host of trip %s can reply to its review"
                    .formatted(bookingId));
        }
        if (!carReviewShown) {
            throw new BusinessRuleViolationException("You can reply once the renter's review is published");
        }
        if (Objects.nonNull(hostReply)) {
            throw new BusinessRuleViolationException("You have already replied to this review");
        }
        if (!now.isBefore(replyClosesAt())) {
            throw new BusinessRuleViolationException("Replies are possible for %d days after a review is published"
                    .formatted(REPLY_WINDOW.toDays()));
        }
        this.hostReply = new Reply(text, now);
    }

    /** Staff take the renter's published review down. It stays stored and leaves the car's and host's ratings. */
    public void removeCarReview(RemovalReason reason, String note, Instant now) {
        if (!carReviewShown) {
            throw new BusinessRuleViolationException("Only a published review that is shown can be removed");
        }
        this.carReviewRemoval = new Removal(reason, note, now);
        this.carReviewShown = false;
        registerEvent(CarReviewRemoved.of(bookingId.value(), listingId.value(), hostId.value()));
    }

    /** Staff take the host's published review of the renter down. It stays stored and leaves the renter's rating. */
    public void removeRenterReview(RemovalReason reason, String note, Instant now) {
        if (!renterReviewShown) {
            throw new BusinessRuleViolationException("Only a published review that is shown can be removed");
        }
        this.renterReviewRemoval = new Removal(reason, note, now);
        this.renterReviewShown = false;
        registerEvent(RenterReviewRemoved.of(bookingId.value(), renterId.value()));
    }

    /**
     * The renter's review as this side may read it: the renter always reads their own; the host only once it is
     * published and not removed (double-blind).
     */
    public Optional<CarReview> carReviewSeenBy(Party viewer) {
        return switch (viewer) {
            case RENTER -> Optional.ofNullable(carReview);
            case HOST -> carReviewShown ? Optional.of(carReview) : Optional.empty();
        };
    }

    /** The host's review as this side may read it: the host always reads their own; the renter only once shown. */
    public Optional<RenterReview> renterReviewSeenBy(Party viewer) {
        return switch (viewer) {
            case HOST -> Optional.ofNullable(renterReview);
            case RENTER -> renterReviewShown ? Optional.of(renterReview) : Optional.empty();
        };
    }

    /** This side has written its review. */
    public boolean hasWritten(Party party) {
        return switch (party) {
            case RENTER -> Objects.nonNull(carReview);
            case HOST -> Objects.nonNull(renterReview);
        };
    }

    /** The review period is running: each side may still write or change its review. */
    public boolean isOpenAt(Instant now) {
        return status == TripReviewStatus.OPEN && now.isBefore(closesAt);
    }

    /** This side has not written its review and still can. */
    public boolean awaitsReviewFrom(Party party, Instant now) {
        return isOpenAt(now) && !hasWritten(party);
    }

    /** The host may reply to the renter's review now. */
    public boolean canReply(Party party, Instant now) {
        return party == Party.HOST && carReviewShown && Objects.isNull(hostReply) && now.isBefore(replyClosesAt());
    }

    public boolean isCarReviewRemoved() {
        return Objects.nonNull(carReviewRemoval);
    }

    public boolean isRenterReviewRemoved() {
        return Objects.nonNull(renterReviewRemoval);
    }

    /** The other side's display name, as this side sees it. */
    public String counterpartNameFor(Party viewer) {
        return viewer == Party.RENTER ? hostName : renterName;
    }

    private Instant replyClosesAt() {
        return Objects.isNull(publishedAt) ? Instant.MIN : publishedAt.plus(REPLY_WINDOW);
    }

    private void ensureOpen(Instant now) {
        if (!isOpenAt(now)) {
            throw new BusinessRuleViolationException(status == TripReviewStatus.OPEN
                    ? "The review period for this trip has ended"
                    : "The reviews of this trip are published and can't be changed");
        }
    }

    private void publish(Instant now) {
        if (!hasWritten(Party.RENTER) && !hasWritten(Party.HOST)) {
            this.status = TripReviewStatus.CLOSED;
            return;
        }
        this.status = TripReviewStatus.PUBLISHED;
        this.publishedAt = now;
        this.carReviewShown = hasWritten(Party.RENTER);
        this.renterReviewShown = hasWritten(Party.HOST);
        registerEvent(TripReviewsPublished.of(bookingId.value(), listingId.value(), renterId.value(), hostId.value(),
                carName, carReviewShown ? carReview.rating() : null,
                renterReviewShown ? renterReview.rating() : null));
    }
}
