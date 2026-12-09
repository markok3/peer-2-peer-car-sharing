package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.BaseEntity;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Entity inside the {@link PaymentProfile} aggregate: a card the renter saved. Removed cards are kept with
 * {@code removedAt} set (history, and trips they paid for still point at them). Only the profile creates and changes
 * cards.
 * <p>
 * Persisted in {@code payments.saved_cards}.
 */
@Entity
@Table(name = "saved_cards", schema = "payments")
@Audited
@AuditTable(value = "saved_cards_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.saved_cards SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class SavedCard extends BaseEntity {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private SavedCardId id;

    /** The profile this card belongs to, by id (the {@code renter_id} foreign key). */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id", updatable = false))
    private RenterId renterId;

    /** The card at the payment provider. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "gateway_ref", updatable = false))
    private GatewayReference gatewayReference;

    @Embedded
    private CardDetails details;

    @Column(name = "default_card")
    private boolean defaultCard;

    private Instant addedAt;

    /** {@code null} while the card can be used. */
    private Instant removedAt;

    private SavedCard(SavedCardId id, RenterId renterId, GatewayReference gatewayReference, CardDetails details,
                      Instant addedAt) {
        this.id = Guard.notNull(id, "id");
        this.renterId = Guard.notNull(renterId, "renterId");
        this.gatewayReference = Guard.notNull(gatewayReference, "gatewayReference");
        this.details = Guard.notNull(details, "details");
        this.addedAt = Guard.notNull(addedAt, "addedAt");
    }

    static SavedCard add(SavedCardId id, RenterId renterId, GatewayReference gatewayReference, CardDetails details,
                         Instant now) {
        return new SavedCard(id, renterId, gatewayReference, details, now);
    }

    void makeDefault() {
        this.defaultCard = true;
    }

    void clearDefault() {
        this.defaultCard = false;
    }

    void remove(Instant now) {
        this.removedAt = now;
        this.defaultCard = false;
    }

    public boolean isActive() {
        return Objects.isNull(removedAt);
    }

    @Override
    public SavedCardId getId() {
        return id;
    }
}
