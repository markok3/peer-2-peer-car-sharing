package com.carsharing.booking.infrastructure.persistence.entity;

import com.carsharing.shared.infrastructure.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;

@Entity
@Table(name = "renters", schema = "booking")
@Audited
@SQLDelete(sql = "UPDATE booking.renters SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
public class RenterJpaEntity extends BaseEntity {

    @Id
    private UUID id;

    @Column(name = "license_valid_until")
    private LocalDate licenseValidUntil;

    @Column(name = "active", nullable = false)
    private boolean active;
}
