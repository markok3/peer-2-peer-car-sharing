package com.carsharing.notifications.domain.repository;

import com.carsharing.notifications.domain.model.RecipientContact;
import com.carsharing.notifications.domain.model.RecipientContactId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Notifications' contact copies. Only the operations declared here exist. */
public interface RecipientContactRepository extends Repository<RecipientContact, RecipientContactId> {

    RecipientContact save(RecipientContact contact);

    Optional<RecipientContact> findById(RecipientContactId id);
}
