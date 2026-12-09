package com.carsharing.payments.domain.repository;

import com.carsharing.payments.domain.model.PaymentProfile;
import com.carsharing.payments.domain.model.RenterId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Payment profiles are never deleted. Saving publishes the profile's events. */
public interface PaymentProfileRepository extends Repository<PaymentProfile, RenterId> {

    PaymentProfile save(PaymentProfile profile);

    Optional<PaymentProfile> findById(RenterId id);
}
