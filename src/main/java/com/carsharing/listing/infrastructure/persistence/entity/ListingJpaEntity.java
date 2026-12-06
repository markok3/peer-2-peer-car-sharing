package com.carsharing.listing.infrastructure.persistence.entity;

import com.carsharing.listing.domain.model.BodyType;
import com.carsharing.listing.domain.model.Feature;
import com.carsharing.listing.domain.model.FuelType;
import com.carsharing.listing.domain.model.ListingStatus;
import com.carsharing.listing.domain.model.Transmission;
import com.carsharing.shared.infrastructure.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;
import org.hibernate.type.SqlTypes;

/**
 * One row per listing. Searchable attributes are plain columns; features and photos are JSONB arrays.
 */
@Entity
@Table(name = "listings", schema = "listing")
@Audited
@SQLDelete(sql = "UPDATE listing.listings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@Setter
@NoArgsConstructor
public class ListingJpaEntity extends BaseEntity {

    @Id
    private UUID id;

    @Column(name = "host_id", nullable = false)
    private UUID hostId;

    // Car
    @Column(name = "make", nullable = false, length = 50)
    private String make;

    @Column(name = "model", nullable = false, length = 50)
    private String model;

    @Column(name = "production_year", nullable = false)
    private int productionYear;

    @Column(name = "plate", nullable = false, length = 15)
    private String plate;

    @Column(name = "vin", length = 17)
    private String vin;

    @Enumerated(EnumType.STRING)
    @Column(name = "body_type", nullable = false, length = 20)
    private BodyType bodyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transmission", nullable = false, length = 20)
    private Transmission transmission;

    @Enumerated(EnumType.STRING)
    @Column(name = "fuel_type", nullable = false, length = 20)
    private FuelType fuelType;

    @Column(name = "seats", nullable = false)
    private int seats;

    @Column(name = "doors", nullable = false)
    private int doors;

    // Features
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features", nullable = false, columnDefinition = "jsonb")
    private Set<Feature> features = new HashSet<>();

    // Rental terms
    @Column(name = "min_age", nullable = false)
    private int minAge;

    @Column(name = "min_license_years", nullable = false)
    private int minLicenseYears;

    @Column(name = "daily_mileage_limit")
    private Integer dailyMileageLimit;

    @Column(name = "smoking_allowed", nullable = false)
    private boolean smokingAllowed;

    @Column(name = "pets_allowed", nullable = false)
    private boolean petsAllowed;

    // Location
    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    // Price
    @Column(name = "daily_price_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal dailyPriceAmount;

    @Column(name = "daily_price_currency", nullable = false, length = 3)
    private String dailyPriceCurrency;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "photo_urls", nullable = false, columnDefinition = "jsonb")
    private List<String> photoUrls = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ListingStatus status;
}
