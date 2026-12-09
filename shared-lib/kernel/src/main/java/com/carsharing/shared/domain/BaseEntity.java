package com.carsharing.shared.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.Getter;
import org.hibernate.Hibernate;
import org.hibernate.envers.Audited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Base class for every persisted aggregate and entity. The domain model is the persisted model, so this lives
 * in the domain layer. It has getters only: the fields are filled by JPA, Spring Data auditing and the database.
 * <ul>
 *   <li><b>Auditing:</b> who created and last updated the row, and when. Filled by Spring Data auditing with the
 *       auditor from {@link com.carsharing.shared.audit.AuditAwareImpl}.</li>
 *   <li><b>Change history:</b> subclasses are {@code @Audited}, so Hibernate Envers stores every version of the row
 *       in {@code audit.<table>_aud}, linked to {@code audit.revisions} (time + who).</li>
 *   <li><b>Soft delete:</b> rows are never physically deleted. Subclasses declare {@code @SQLDelete} (turns a delete
 *       into an update of {@code deleted}) and {@code @SQLRestriction("deleted = false")} (hides deleted rows).</li>
 *   <li><b>Optimistic locking:</b> {@code version} protects against lost updates. It is {@code null} until the
 *       first save, which is how Spring Data tells a new aggregate (insert) from an existing one (update).</li>
 *   <li><b>Identity:</b> two instances are equal when they are the same entity type with the same id
 *       ({@link #getId()}, the typed id each subclass declares).</li>
 * </ul>
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Audited
@Getter
public abstract class BaseEntity {

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @CreatedBy
    @Column(name = "created_by", updatable = false)
    private String createdBy;

    @LastModifiedDate
    @Column(name = "updated_at", insertable = false)
    private LocalDateTime updatedAt;

    @LastModifiedBy
    @Column(name = "updated_by", insertable = false)
    private String updatedBy;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /**
     * The typed id of the aggregate or entity (for example {@code BookingId}).
     */
    public abstract Object getId();

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (Objects.isNull(other) || Hibernate.getClass(this) != Hibernate.getClass(other)) {
            return false;
        }
        return Objects.nonNull(getId()) && getId().equals(((BaseEntity) other).getId());
    }

    @Override
    public final int hashCode() {
        return Objects.hash(Hibernate.getClass(this));
    }
}
