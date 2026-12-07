package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.dto.RealtimeEvent;
import com.carsharing.messaging.application.mapper.MessagingDtoMapper;
import com.carsharing.messaging.application.port.IPresence;
import com.carsharing.messaging.application.port.IRealtimePublisher;
import com.carsharing.messaging.application.port.PresenceChanged;
import com.carsharing.messaging.application.service.IRealtimeService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.event.ConversationRead;
import com.carsharing.messaging.domain.event.MessagePhotosChanged;
import com.carsharing.messaging.domain.event.MessageReactionChanged;
import com.carsharing.messaging.domain.model.Conversation;
import com.carsharing.messaging.domain.model.ConversationId;
import com.carsharing.messaging.domain.model.Message;
import com.carsharing.messaging.domain.model.MessageId;
import com.carsharing.messaging.domain.model.ParticipantImage;
import com.carsharing.messaging.domain.repository.ConversationRepository;
import com.carsharing.messaging.domain.repository.MessageRepository;
import com.carsharing.messaging.domain.repository.ParticipantPhotoRepository;
import com.carsharing.messaging.domain.repository.ParticipantImageRepository;
import com.carsharing.messaging.events.ConversationStarted;
import com.carsharing.messaging.events.MessageSent;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pushes Messaging's changes to both participants (see {@link IRealtimeService}). Each side gets its own view
 * (a notice in its own wording, its own unread count). Nothing here changes state.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RealtimeServiceImpl implements IRealtimeService {

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final ParticipantPhotoRepository photos;
    private final ParticipantImageRepository participantImages;
    private final IRealtimePublisher publisher;
    private final IPresence presence;
    private final MessagingDtoMapper mapper;

    @Override
    public void conversationStarted(ConversationStarted event) {
        conversations.findById(new ConversationId(event.conversationId())).ifPresent(conversation -> {
            for (ParticipantRole role : ParticipantRole.values()) {
                ParticipantRole other = role.counterpart();
                UUID otherId = conversation.participant(other).accountId();
                publisher.publish(role, conversation.participant(role).accountId(),
                        new RealtimeEvent(RealtimeEvent.CONVERSATION_STARTED, event.conversationId(),
                                mapper.toResponse(conversation, role, presence.statusOf(other, otherId),
                                        photos.thumbnailOf(other, otherId))));
            }
        });
    }

    @Override
    public void messageSent(MessageSent event) {
        messages.findById(new MessageId(event.messageId())).ifPresent(message ->
                toBoth(event.renterId(), event.hostId(), RealtimeEvent.MESSAGE_SENT, message));
    }

    @Override
    public void reactionChanged(MessageReactionChanged event) {
        messageChanged(event.messageId(), RealtimeEvent.REACTION_CHANGED);
    }

    @Override
    public void photosChanged(MessagePhotosChanged event) {
        messageChanged(event.messageId(), RealtimeEvent.MESSAGE_UPDATED);
    }

    @Override
    public void conversationRead(ConversationRead event) {
        RealtimeEvent push = new RealtimeEvent(RealtimeEvent.CONVERSATION_READ, event.conversationId(),
                mapper.toReadMarker(event.conversationId(), event.readerRole(), event.upToSequence()));
        publisher.publish(ParticipantRole.RENTER, event.renterId(), push);
        publisher.publish(ParticipantRole.HOST, event.hostId(), push);
    }

    @Override
    public void presenceChanged(PresenceChanged change) {
        List<Conversation> theirs = change.role() == ParticipantRole.RENTER
                ? conversations.findByRenter_AccountIdOrderByLastActivityAtDesc(change.accountId())
                : conversations.findByHost_AccountIdOrderByLastActivityAtDesc(change.accountId());
        ParticipantRole counterpart = change.role().counterpart();
        for (Conversation conversation : theirs) {
            publisher.publish(counterpart, conversation.participant(counterpart).accountId(),
                    new RealtimeEvent(RealtimeEvent.PRESENCE_CHANGED, conversation.getId().value(),
                            mapper.toPresence(change.role(), change.accountId(), change.status())));
        }
    }

    private void messageChanged(UUID messageId, String type) {
        messages.findById(new MessageId(messageId)).ifPresent(message ->
                conversations.findById(message.getConversationId()).ifPresent(conversation ->
                        toBoth(conversation.getRenter().accountId(), conversation.getHost().accountId(), type,
                                message)));
    }

    /** Each side gets the message as it is now, its photos too (from Messaging's copy of the images). */
    private void toBoth(UUID renterId, UUID hostId, String type, Message message) {
        UUID conversationId = message.getConversationId().value();
        List<ParticipantImage> images = participantImages.findAllById(message.getPhotoIds());
        publisher.publish(ParticipantRole.RENTER, renterId,
                new RealtimeEvent(type, conversationId, mapper.toResponse(message, ParticipantRole.RENTER, images)));
        publisher.publish(ParticipantRole.HOST, hostId,
                new RealtimeEvent(type, conversationId, mapper.toResponse(message, ParticipantRole.HOST, images)));
    }
}
