package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.config.MessagingProperties;
import com.carsharing.messaging.application.dto.ConversationResponse;
import com.carsharing.messaging.application.dto.MarkReadRequest;
import com.carsharing.messaging.application.dto.MessagePageResponse;
import com.carsharing.messaging.application.dto.MessageResponse;
import com.carsharing.messaging.application.dto.ReactRequest;
import com.carsharing.messaging.application.dto.SendMessageRequest;
import com.carsharing.messaging.application.mapper.MessagingDtoMapper;
import com.carsharing.messaging.application.port.IPresence;
import com.carsharing.messaging.application.service.IConversationService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.exception.ConversationNotFoundException;
import com.carsharing.messaging.domain.exception.MessageNotFoundException;
import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.messaging.domain.model.Conversation;
import com.carsharing.messaging.domain.model.ConversationId;
import com.carsharing.messaging.domain.model.ImageId;
import com.carsharing.messaging.domain.model.Message;
import com.carsharing.messaging.domain.model.MessageId;
import com.carsharing.messaging.domain.model.ParticipantImage;
import com.carsharing.messaging.domain.repository.ConversationRepository;
import com.carsharing.messaging.domain.repository.MessageRepository;
import com.carsharing.messaging.domain.repository.ParticipantPhotoRepository;
import com.carsharing.messaging.domain.repository.ParticipantImageRepository;
import com.carsharing.shared.security.AuthenticatedUser;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of a renter or host in their conversations (see {@link IConversationService}). Orchestrates; the rules
 * live in {@link Conversation} and {@link Message}. Sending is the documented exception to one aggregate per
 * transaction: the locked conversation numbers the message and both are saved together.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ConversationServiceImpl implements IConversationService {

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final ParticipantPhotoRepository photos;
    private final ParticipantImageRepository participantImages;
    private final MessagingDtoMapper mapper;
    private final IPresence presence;
    private final MessagingProperties properties;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<ConversationResponse> inbox(AuthenticatedUser user) {
        Actor actor = mapper.toActor(user);
        List<Conversation> found = actor.role() == ParticipantRole.RENTER
                ? conversations.findByRenter_AccountIdOrderByLastActivityAtDesc(actor.accountId())
                : conversations.findByHost_AccountIdOrderByLastActivityAtDesc(actor.accountId());
        return found.stream().map(conversation -> respond(conversation, actor.role())).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationResponse get(AuthenticatedUser user, UUID conversationId) {
        Actor actor = mapper.toActor(user);
        Conversation conversation = load(mapper.toConversationId(conversationId));
        conversation.ensureParticipant(actor);
        return respond(conversation, actor.role());
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationResponse with(AuthenticatedUser user, UUID counterpartId) {
        Actor actor = mapper.toActor(user);
        UUID renterId = actor.role() == ParticipantRole.RENTER ? actor.accountId() : counterpartId;
        UUID hostId = actor.role() == ParticipantRole.HOST ? actor.accountId() : counterpartId;
        Conversation conversation = conversations.findByRenter_AccountIdAndHost_AccountId(renterId, hostId)
                .orElseThrow(() -> new ConversationNotFoundException(counterpartId));
        return respond(conversation, actor.role());
    }

    @Override
    @Transactional(readOnly = true)
    public MessagePageResponse history(AuthenticatedUser user, UUID conversationId, Long before, Integer limit) {
        Actor actor = mapper.toActor(user);
        Conversation conversation = load(mapper.toConversationId(conversationId));
        conversation.ensureParticipant(actor);
        int size = Math.clamp(Objects.requireNonNullElse(limit, properties.pageSize()), 1, properties.maxPageSize());
        Limit fetch = Limit.of(size + 1);
        List<Message> newestFirst = Objects.isNull(before)
                ? messages.findByConversationIdOrderBySequenceDesc(conversation.getId(), fetch)
                : messages.findByConversationIdAndSequenceLessThanOrderBySequenceDesc(conversation.getId(), before, fetch);
        boolean hasMore = newestFirst.size() > size;
        List<Message> page = new ArrayList<>(newestFirst.subList(0, Math.min(size, newestFirst.size())));
        Collections.reverse(page);
        Long oldest = page.isEmpty() ? null : page.getFirst().getSequence();
        return new MessagePageResponse(mapper.toResponses(page, actor.role(), imagesOf(page)), hasMore, oldest);
    }

    @Override
    public MessageResponse send(AuthenticatedUser user, UUID conversationId, SendMessageRequest request) {
        Actor actor = mapper.toActor(user);
        ConversationId id = mapper.toConversationId(conversationId);
        Conversation conversation = conversations.findForPostingById(id)
                .orElseThrow(() -> new ConversationNotFoundException(id));
        List<ImageId> photoIds = mapper.toImageIds(request.photoIds());
        List<ParticipantImage> knownImages = participantImages.findAllById(photoIds);
        Message message = conversation.post(MessageId.newId(), actor, request.text(), photoIds, knownImages,
                clock.instant());
        conversations.save(conversation);
        return mapper.toResponse(messages.save(message), actor.role(), knownImages);
    }

    @Override
    public MessageResponse react(AuthenticatedUser user, UUID conversationId, UUID messageId, ReactRequest request) {
        Actor actor = mapper.toActor(user);
        Conversation conversation = load(mapper.toConversationId(conversationId));
        Message message = loadMessage(conversation, mapper.toMessageId(messageId));
        message.react(conversation, actor, request.emoji(), clock.instant());
        return mapper.toResponse(messages.save(message), actor.role(), imagesOf(List.of(message)));
    }

    @Override
    public MessageResponse removeReaction(AuthenticatedUser user, UUID conversationId, UUID messageId) {
        Actor actor = mapper.toActor(user);
        Conversation conversation = load(mapper.toConversationId(conversationId));
        Message message = loadMessage(conversation, mapper.toMessageId(messageId));
        message.removeReaction(conversation, actor, clock.instant());
        return mapper.toResponse(messages.save(message), actor.role(), imagesOf(List.of(message)));
    }

    @Override
    public ConversationResponse markRead(AuthenticatedUser user, UUID conversationId, MarkReadRequest request) {
        Actor actor = mapper.toActor(user);
        Conversation conversation = load(mapper.toConversationId(conversationId));
        conversation.markRead(actor, request.upToSequence(), clock.instant());
        return respond(conversations.save(conversation), actor.role());
    }

    /** Messaging's copy of the images the messages show, so their photos show as they are right now. */
    private List<ParticipantImage> imagesOf(List<Message> shown) {
        return participantImages.findAllById(shown.stream().flatMap(message -> message.getPhotoIds().stream()).toList());
    }

    private Conversation load(ConversationId id) {
        return conversations.findById(id).orElseThrow(() -> new ConversationNotFoundException(id));
    }

    private Message loadMessage(Conversation conversation, MessageId id) {
        return messages.findByIdAndConversationId(id, conversation.getId())
                .orElseThrow(() -> new MessageNotFoundException(id));
    }

    private ConversationResponse respond(Conversation conversation, ParticipantRole viewer) {
        ParticipantRole other = viewer.counterpart();
        UUID otherId = conversation.participant(other).accountId();
        return mapper.toResponse(conversation, viewer, presence.statusOf(other, otherId),
                photos.thumbnailOf(other, otherId));
    }
}
