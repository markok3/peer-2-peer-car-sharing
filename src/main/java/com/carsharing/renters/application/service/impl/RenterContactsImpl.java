package com.carsharing.renters.application.service.impl;

import com.carsharing.renters.RenterContact;
import com.carsharing.renters.RenterContacts;
import com.carsharing.renters.domain.model.RenterId;
import com.carsharing.renters.domain.repository.RenterAccountRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link RenterContacts} from the renter accounts. Read-only.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RenterContactsImpl implements RenterContacts {

    private final RenterAccountRepository renters;

    @Override
    public Optional<RenterContact> contactOf(UUID renterId) {
        return renters.findById(new RenterId(renterId))
                .map(renter -> new RenterContact(renterId, renter.getEmail().value(),
                        renter.getName().firstName(), renter.getName().lastName(),
                        renter.getEmailPreferences().tripUpdates(), renter.getEmailPreferences().tipsAndOffers()));
    }
}
