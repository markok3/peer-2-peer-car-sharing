package com.carsharing.booking.infrastructure.persistence.entity;

import com.carsharing.shared.infrastructure.persistence.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;

@Entity
@Table(name = "car_calendars", schema = "booking")
@Audited
@SQLDelete(sql = "UPDATE booking.car_calendars SET deleted = true, deleted_at = now() WHERE listing_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
public class CarCalendarJpaEntity extends BaseEntity {

    @Id
    @Column(name = "listing_id")
    private UUID listingId;

    @Column(name = "host_id", nullable = false)
    private UUID hostId;

    @Column(name = "daily_price_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal dailyPriceAmount;

    @Column(name = "daily_price_currency", nullable = false, length = 3)
    private String dailyPriceCurrency;

    @Column(name = "bookable", nullable = false)
    private boolean bookable;

    /**
     * Reservations are never removed from this list: released ones are kept with {@code active = false}.
     */
    @OneToMany(mappedBy = "calendar", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @OrderBy("startDate")
    private List<ReservationJpaEntity> reservations = new ArrayList<>();

    public void addReservation(ReservationJpaEntity reservation) {
        reservation.setCalendar(this);
        reservations.add(reservation);
    }
}
