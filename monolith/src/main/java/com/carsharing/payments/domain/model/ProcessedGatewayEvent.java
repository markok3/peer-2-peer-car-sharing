package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * A provider webhook event Payments has already handled. Providers deliver events more than once; the event id is the
 * primary key, so the same event is applied once, in the same transaction as its effect.
 * Persisted in {@code payments.processed_gateway_events}.
 */
@Entity
@Table(name = "processed_gateway_events", schema = "payments")
@Audited
@AuditTable(value = "processed_gateway_events_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.processed_gateway_events SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ProcessedGatewayEvent extends BaseAggregateRoot {

    @Id
    @Column(name = "id")
    private String id;

    private String type;

    private Instant receivedAt;

    private ProcessedGatewayEvent(String id, String type, Instant receivedAt) {
        this.id = Guard.notBlank(id, "eventId");
        Guard.isTrue(id.length() <= 255, "eventId is too long");
        type = Guard.notBlank(type, "type");
        this.type = type.length() > 100 ? type.substring(0, 100) : type;
        this.receivedAt = Guard.notNull(receivedAt, "receivedAt");
    }

    public static ProcessedGatewayEvent of(String eventId, String type, Instant now) {
        return new ProcessedGatewayEvent(eventId, type, now);
    }

    @Override
    public String getId() {
        return id;
    }
}
