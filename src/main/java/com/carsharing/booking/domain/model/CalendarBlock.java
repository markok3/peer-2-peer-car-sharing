package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.BaseEntity;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Entity inside the {@link CarCalendar} aggregate: days the host blocked, so the car cannot be booked or requested
 * then (the host uses it, it is at the garage). Unblocked blocks are kept with {@code active = false}. Only the
 * calendar creates and changes blocks.
 * <p>
 * Persisted in {@code booking.calendar_blocks}.
 */
@Entity
@Table(name = "calendar_blocks", schema = "booking")
@Audited
@AuditTable(value = "calendar_blocks_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.calendar_blocks SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class CalendarBlock extends BaseEntity {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private BlockId id;

    /** The calendar this block belongs to, by id (the {@code listing_id} foreign key). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id", updatable = false))
    private ListingId listingId;

    /** From the first blocked day up to (not including) {@code endDate}. */
    @Embedded
    private DateRange period;

    /** The host's own note ("Family trip"); only the host sees it. */
    private String note;

    private boolean active;

    private CalendarBlock(BlockId id, ListingId listingId, DateRange period, String note) {
        this.id = Guard.notNull(id, "id");
        this.listingId = Guard.notNull(listingId, "listingId");
        this.period = Guard.notNull(period, "period");
        this.note = note == null || note.isBlank() ? null : note.strip();
        this.active = true;
    }

    static CalendarBlock of(BlockId id, ListingId listingId, DateRange period, String note) {
        return new CalendarBlock(id, listingId, period, note);
    }

    void remove() {
        this.active = false;
    }

    public boolean blocks(DateRange other) {
        return active && period.overlaps(other);
    }
}
