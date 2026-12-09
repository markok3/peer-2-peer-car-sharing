package com.carsharing.notifications.infrastructure.directory;

import com.carsharing.notifications.application.port.IRecipientDirectory;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.notifications.domain.model.Recipient;
import com.carsharing.notifications.domain.model.RecipientContact;
import com.carsharing.notifications.domain.model.RecipientContactId;
import com.carsharing.notifications.domain.repository.RecipientContactRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link IRecipientDirectory} from Notifications' own copies ({@link RecipientContact}, migration step 0b).
 * Notifications no longer asks Renters or Hosts: after the split it needs no call back into Accounts.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CopiedRecipientDirectory implements IRecipientDirectory {

    private final RecipientContactRepository contacts;

    @Override
    public Optional<Recipient> find(RecipientKind kind, UUID accountId) {
        return contacts.findById(RecipientContactId.of(kind, accountId)).map(RecipientContact::toRecipient);
    }
}
