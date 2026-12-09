package com.carsharing.messaging.application.service;

import com.carsharing.messaging.application.dto.ConversationResponse;
import com.carsharing.messaging.application.dto.MarkReadRequest;
import com.carsharing.messaging.application.dto.MessagePageResponse;
import com.carsharing.messaging.application.dto.MessageResponse;
import com.carsharing.messaging.application.dto.ReactRequest;
import com.carsharing.messaging.application.dto.SendMessageRequest;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;

/** Use cases of a renter or host in their conversations. */
public interface IConversationService {

    /** The caller's inbox, newest activity first. */
    List<ConversationResponse> inbox(AuthenticatedUser user);

    ConversationResponse get(AuthenticatedUser user, UUID conversationId);

    /** The caller's conversation with a host (when the caller is a renter) or a renter (when a host). */
    ConversationResponse with(AuthenticatedUser user, UUID counterpartId);

    /** History, oldest to newest: the latest page when {@code before} is null, otherwise the page before it. */
    MessagePageResponse history(AuthenticatedUser user, UUID conversationId, Long before, Integer limit);

    MessageResponse send(AuthenticatedUser user, UUID conversationId, SendMessageRequest request);

    MessageResponse react(AuthenticatedUser user, UUID conversationId, UUID messageId, ReactRequest request);

    MessageResponse removeReaction(AuthenticatedUser user, UUID conversationId, UUID messageId);

    ConversationResponse markRead(AuthenticatedUser user, UUID conversationId, MarkReadRequest request);
}
