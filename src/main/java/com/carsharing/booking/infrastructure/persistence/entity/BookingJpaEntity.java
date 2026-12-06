package com.carsharing.booking.infrastructure.persistence.entity;

import com.carsharing.booking.domain.model.BookingStatus;
import com.carsharing.shared.infrastructure.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;

@Entity
@Table(name = "bookings", schema = "booking")
@Audited
@SQLDelete(sql = "UPDATE booking.bookings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
public class BookingJpaEntity extends BaseEntity {

    @Id
    private UUID id;

    @Column(name = "listing_id", nullable = false)
    private UUID listingId;

    @Column(name = "renter_id", nullable = false)
    private UUID renterId;

    @Column(name = "host_id", nullable = false)
    private UUID hostId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "total_price_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPriceAmount;

    @Column(name = "total_price_currency", nullable = false, length = 3)
    private String totalPriceCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BookingStatus status;
}
