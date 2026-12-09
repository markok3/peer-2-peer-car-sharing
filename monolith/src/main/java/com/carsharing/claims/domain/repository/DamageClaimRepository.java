package com.carsharing.claims.domain.repository;

import com.carsharing.claims.domain.enums.ClaimStatus;
import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.claims.domain.model.ClaimId;
import com.carsharing.claims.domain.model.DamageClaim;
import com.carsharing.claims.domain.model.HostId;
import com.carsharing.claims.domain.model.ListingId;
import com.carsharing.claims.domain.model.RenterId;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

/**
 * Damage claims are never deleted: a withdrawn or decided claim keeps its row.
 * <p>
 * Spring Data repository of the {@link DamageClaim} aggregate. Saving publishes its domain events. Staff searches are
 * {@link DamageClaimSpecifications}.
 */
public interface DamageClaimRepository extends Repository<DamageClaim, ClaimId>,
        JpaSpecificationExecutor<DamageClaim> {

    DamageClaim save(DamageClaim claim);

    Optional<DamageClaim> findById(ClaimId id);

    /**
     * The claim, its row locked until the transaction ends: a new timeline entry is numbered from the claim, so
     * entries written at the same time get consecutive sequences instead of a version conflict.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<DamageClaim> findForUpdateById(ClaimId id);

    Optional<DamageClaim> findByBookingId(BookingId bookingId);

    boolean existsByBookingId(BookingId bookingId);

    /** A host's claims, newest first. */
    List<DamageClaim> findTop100ByHostIdOrderByFiledAtDesc(HostId hostId);

    /** A host's claims about one car, newest first. */
    List<DamageClaim> findTop100ByHostIdAndListingIdOrderByFiledAtDesc(HostId hostId, ListingId listingId);

    /** Claims about a renter's trips, newest first. */
    List<DamageClaim> findTop100ByRenterIdOrderByFiledAtDesc(RenterId renterId);

    /** Claims whose renter didn't answer in time and wait to go to review. */
    List<DamageClaim> findByStatusAndAnswerDueAtLessThanEqual(ClaimStatus status, Instant now);

    long countByStatus(ClaimStatus status);
}
