package com.carsharing.shared.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

/**
 * One Hibernate Envers revision: a committed transaction that changed audited entities,
 * with the time and the actor who made it. The per-entity history lives in the {@code audit.*_aud} tables.
 */
@Entity
@Table(name = "revisions", schema = "audit")
@RevisionEntity(AuditRevisionListener.class)
@Getter
@Setter
public class AuditRevision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @RevisionNumber
    private Long id;

    @RevisionTimestamp
    @Column(name = "revision_timestamp", nullable = false)
    private long timestamp;

    @Column(name = "changed_by", nullable = false, length = 100)
    private String changedBy;
}
