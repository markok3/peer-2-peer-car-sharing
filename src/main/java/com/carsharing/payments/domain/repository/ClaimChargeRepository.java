package com.carsharing.payments.domain.repository;

import com.carsharing.payments.domain.enums.ClaimChargeStatus;
import com.carsharing.payments.domain.model.ClaimCharge;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.RenterId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Claim charges (claims v2). Never deleted. */
public interface ClaimChargeRepository extends Repository<ClaimCharge, ClaimChargeId> {

    ClaimCharge save(ClaimCharge charge);

    Optional<ClaimCharge> findById(ClaimChargeId id);

    boolean existsById(ClaimChargeId id);

    List<ClaimCharge> findByIdIn(Collection<ClaimChargeId> ids);

    /** The charge whose current attempt is this request at the provider (webhooks). */
    Optional<ClaimCharge> findByIntent(GatewayReference intent);

    /** A renter's claim charges, newest first. */
    List<ClaimCharge> findByRenterIdOrderByDueSinceDesc(RenterId renterId);

    /** Claims v3: what a renter still owes (to refuse new trips while a claim is overdue). */
    List<ClaimCharge> findByRenterIdAndStatusNot(RenterId renterId, ClaimChargeStatus status);

    /** Claims v3: the claims still to be collected. */
    List<ClaimCharge> findByStatusNot(ClaimChargeStatus status);
}
