package com.carsharing.messaging.domain.repository;

import com.carsharing.messaging.domain.model.Conversation;
import com.carsharing.messaging.domain.model.ConversationId;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

/**
 * Conversations are never deleted. Spring Data repository of the {@link Conversation} aggregate; saving publishes
 * its domain events.
 */
public interface ConversationRepository extends Repository<Conversation, ConversationId> {

    Conversation save(Conversation conversation);

    Optional<Conversation> findById(ConversationId id);

    /**
     * Loads the conversation and locks its row until the transaction ends ({@code SELECT ... FOR UPDATE}), so two
     * messages posted at the same time get consecutive sequences instead of a version conflict.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Conversation> findForPostingById(ConversationId id);

    /** The pair's conversation, locked like {@link #findForPostingById}, to post a booking notice. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Conversation> findForPostingByRenter_AccountIdAndHost_AccountId(UUID renterId, UUID hostId);

    /** At most one per pair (constraint {@code conversations_one_per_pair}). */
    Optional<Conversation> findByRenter_AccountIdAndHost_AccountId(UUID renterId, UUID hostId);

    /** A renter's inbox, newest activity first. */
    List<Conversation> findByRenter_AccountIdOrderByLastActivityAtDesc(UUID renterId);

    /** A host's inbox, newest activity first. */
    List<Conversation> findByHost_AccountIdOrderByLastActivityAtDesc(UUID hostId);
}
