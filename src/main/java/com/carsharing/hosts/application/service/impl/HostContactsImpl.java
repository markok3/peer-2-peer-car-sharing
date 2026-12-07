package com.carsharing.hosts.application.service.impl;

import com.carsharing.hosts.HostContact;
import com.carsharing.hosts.HostContacts;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.hosts.domain.model.SmsPreferences;
import com.carsharing.hosts.domain.repository.HostAccountRepository;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link HostContacts} from the host accounts. Read-only.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class HostContactsImpl implements HostContacts {

    private final HostAccountRepository hosts;

    @Override
    public Optional<HostContact> contactOf(UUID hostId) {
        return hosts.findById(new HostId(hostId))
                .map(host -> new HostContact(hostId, host.getEmail().value(),
                        host.getName().firstName(), host.getName().lastName(),
                        host.getEmailPreferences().tripUpdates(), host.getEmailPreferences().tipsAndOffers(),
                        Objects.isNull(host.getPhoneNumber()) ? null : host.getPhoneNumber().value(),
                        Objects.requireNonNullElse(host.getSmsPreferences(), SmsPreferences.defaults())
                                .tripUpdates()));
    }
}
