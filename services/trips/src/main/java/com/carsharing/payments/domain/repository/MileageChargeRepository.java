package com.carsharing.payments.domain.repository;

import com.carsharing.payments.domain.enums.MileageDisputeStatus;
import com.carsharing.payments.domain.enums.MileageRefundStatus;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.MileageCharge;
import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.payments.domain.model.RenterId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Charges for extra kilometres (extra mileage v1). Never deleted. */
public interface MileageChargeRepository extends Repository<MileageCharge, MileageChargeId> {

    MileageCharge save(MileageCharge charge);

    Optional<MileageCharge> findById(MileageChargeId id);

    /** The charge whose current attempt is this request at the provider (webhooks). */
    Optional<MileageCharge> findByIntent(GatewayReference intent);

    /** The charge whose decided refund is this one at the provider (webhooks). */
    Optional<MileageCharge> findByRefund(GatewayReference refund);

    /** A renter's charges, newest first (their Resolution centre). */
    List<MileageCharge> findByRenterIdOrderByOpenedAtDesc(RenterId renterId);

    /** A host's charges, newest first (their Resolution centre). */
    List<MileageCharge> findByHostIdOrderByOpenedAtDesc(HostId hostId);

    /** Refunds our team decided that still wait for the provider. */
    List<MileageCharge> findByRefundStatus(MileageRefundStatus status);

    /** The disputes our team still has to decide, oldest first. */
    List<MileageCharge> findByDisputeStatusOrderByDisputedAtAsc(MileageDisputeStatus status);
}
