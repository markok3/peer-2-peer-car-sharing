package com.carsharing.payments.domain.repository;

import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.SecurityDeposit;
import com.carsharing.payments.domain.model.SecurityDepositId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/** Security deposits (security deposit v1). Never deleted. */
public interface SecurityDepositRepository extends Repository<SecurityDeposit, SecurityDepositId> {

    SecurityDeposit save(SecurityDeposit deposit);

    Optional<SecurityDeposit> findById(SecurityDepositId id);

    boolean existsById(SecurityDepositId id);

    /** The deposit whose current hold is this request at the provider (webhooks). */
    Optional<SecurityDeposit> findByHold(GatewayReference hold);

    /** The deposit whose hold attempt in flight is this request at the provider (webhooks). */
    Optional<SecurityDeposit> findByAttemptIntent(GatewayReference intent);

    /** The deposit whose refund is this one at the provider (webhooks). */
    Optional<SecurityDeposit> findByRefund(GatewayReference refund);

    Optional<SecurityDeposit> findByClaimId(UUID claimId);

    /** The deposits still to look after: not final, or with a hold to let go or money to give back. */
    List<SecurityDeposit> findByDoneFalse();
}
