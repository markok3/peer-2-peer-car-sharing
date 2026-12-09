package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.enums.EarningKind;
import com.carsharing.balances.domain.enums.EarningStatus;
import com.carsharing.balances.domain.model.BookingId;
import com.carsharing.balances.domain.model.HostEarning;
import com.carsharing.balances.domain.model.HostEarningId;
import com.carsharing.balances.domain.model.HostId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Host earnings are never deleted. Saving publishes the earning's events. */
public interface HostEarningRepository extends Repository<HostEarning, HostEarningId> {

    HostEarning save(HostEarning earning);

    Optional<HostEarning> findById(HostEarningId id);

    /** At most one per trip payment (unique). */
    Optional<HostEarning> findByTripPaymentId(UUID tripPaymentId);

    /** At most one per booking (unique). */
    Optional<HostEarning> findByBookingIdAndKind(BookingId bookingId, EarningKind kind);

    /** Every earning from one trip, oldest first: the trip's and any damage claim's (staff). */
    List<HostEarning> findByBookingIdOrderByChargedAtAsc(BookingId bookingId);

    /**
     * The earning of a damage claim's payment ({@code CLAIM}, claims v2) or of the deposit that paid it
     * ({@code DEPOSIT}, security deposit v1): at most one of each per claim.
     */
    Optional<HostEarning> findByClaimIdAndKind(UUID claimId, EarningKind kind);

    /** The host's latest earnings, newest trip first. */
    List<HostEarning> findTop100ByHostIdOrderByChargedAtDesc(HostId hostId);

    /** The host's earnings of trips picked up from {@code from} on (earnings history). */
    List<HostEarning> findByHostIdAndTripStartGreaterThanEqual(HostId hostId, LocalDate from);

    /** Released earnings not paid out yet, oldest release first (the payout job's work). */
    @Query("select e.id from HostEarning e where e.status = com.carsharing.balances.domain.enums.EarningStatus.AVAILABLE"
            + " order by e.releasedAt")
    List<HostEarningId> findPayable();

    /** Earnings in this state whose dispute window ended by {@code now}, oldest first. */
    @Query("select e.id from HostEarning e where e.status = :status and e.releaseOn <= :now"
            + " and e.heldForReview = false order by e.releaseOn")
    List<HostEarningId> findDue(EarningStatus status, Instant now);
}
