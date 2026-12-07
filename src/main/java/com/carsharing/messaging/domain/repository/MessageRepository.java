package com.carsharing.messaging.domain.repository;

import com.carsharing.messaging.domain.model.ConversationId;
import com.carsharing.messaging.domain.model.Message;
import com.carsharing.messaging.domain.model.MessageId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.repository.Repository;

/**
 * Messages are never deleted. Spring Data repository of the {@link Message} aggregate; saving publishes its domain
 * events. History is read newest first by sequence (the cursor), backed by the unique index
 * {@code (conversation_id, sequence)}.
 */
public interface MessageRepository extends Repository<Message, MessageId> {

    Message save(Message message);

    Optional<Message> findById(MessageId id);

    Optional<Message> findByIdAndConversationId(MessageId id, ConversationId conversationId);

    /** The newest messages of a conversation, newest first. */
    List<Message> findByConversationIdOrderBySequenceDesc(ConversationId conversationId, Limit limit);

    /** The messages before {@code sequence}, newest first: the next page up. */
    List<Message> findByConversationIdAndSequenceLessThanOrderBySequenceDesc(ConversationId conversationId,
                                                                            long sequence, Limit limit);

    /** A sender's messages with a photo still waiting for Media's answer. */
    List<Message> findBySenderIdAndAwaitingPhotosTrue(UUID senderId);

    /** Whether Booking's event already posted its notice. */
    boolean existsBySourceEventId(UUID sourceEventId);
}
