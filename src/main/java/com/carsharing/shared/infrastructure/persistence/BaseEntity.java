package com.carsharing.shared.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.envers.Audited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Base class for every JPA entity.
 * <ul>
 *   <li><b>Auditing:</b> who created and last updated the row, and when. Filled by Spring Data auditing with the
 *       auditor from {@link com.carsharing.shared.audit.AuditAwareImpl}.</li>
 *   <li><b>Change history:</b> subclasses are {@code @Audited}, so Hibernate Envers stores every version of the row
 *       in {@code audit.<table>_aud}, linked to {@code audit.revisions} (time + who).</li>
 *   <li><b>Soft delete:</b> rows are never physically deleted. Subclasses declare {@code @SQLDelete} (turns a delete
 *       into an update of {@code deleted}) and {@code @SQLRestriction("deleted = false")} (hides deleted rows).</li>
 *   <li><b>Optimistic locking:</b> {@code version} protects against lost updates.</li>
 * </ul>
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Audited
@Getter
@Setter
@ToString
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
    private long version;
}
