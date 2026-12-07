package com.carsharing.messaging.api.controller;

import com.carsharing.messaging.application.dto.ConversationResponse;
import com.carsharing.messaging.application.dto.MarkReadRequest;
import com.carsharing.messaging.application.dto.MessagePageResponse;
import com.carsharing.messaging.application.dto.MessageResponse;
import com.carsharing.messaging.application.dto.ReactRequest;
import com.carsharing.messaging.application.dto.SendMessageRequest;
import com.carsharing.messaging.application.service.IConversationService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. A renter's or host's conversations (Spring Security lets renters and hosts in; {@code Conversation}
 * decides whether this account takes part). Every change is pushed to both sides over the WebSocket too.
 */
@RestController
@RequestMapping("/api/v1/conversations")
@RequiredArgsConstructor
public class ConversationController {

    private final IConversationService conversationService;

    @GetMapping
    public List<ConversationResponse> inbox(@CurrentAccount AuthenticatedUser user) {
        return conversationService.inbox(user);
    }

    @GetMapping("/{conversationId}")
    public ConversationResponse get(@CurrentAccount AuthenticatedUser user, @PathVariable UUID conversationId) {
        return conversationService.get(user, conversationId);
    }

    /** The caller's conversation with this host (caller is a renter) or renter (caller is a host): from a trip page. */
    @GetMapping("/with/{counterpartId}")
    public ConversationResponse with(@CurrentAccount AuthenticatedUser user, @PathVariable UUID counterpartId) {
        return conversationService.with(user, counterpartId);
    }

    /** History, oldest to newest. No {@code before}: the latest page; otherwise the page before that sequence. */
    @GetMapping("/{conversationId}/messages")
    public MessagePageResponse history(@CurrentAccount AuthenticatedUser user, @PathVariable UUID conversationId,
                                       @RequestParam(required = false) Long before,
                                       @RequestParam(required = false) Integer limit) {
        return conversationService.history(user, conversationId, before, limit);
    }

    @PostMapping("/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@CurrentAccount AuthenticatedUser user, @PathVariable UUID conversationId,
                                @Valid @RequestBody SendMessageRequest request) {
        return conversationService.send(user, conversationId, request);
    }

    /** Puts the caller's reaction on a message, replacing theirs. */
    @PutMapping("/{conversationId}/messages/{messageId}/reaction")
    public MessageResponse react(@CurrentAccount AuthenticatedUser user, @PathVariable UUID conversationId,
                                 @PathVariable UUID messageId, @Valid @RequestBody ReactRequest request) {
        return conversationService.react(user, conversationId, messageId, request);
    }

    @DeleteMapping("/{conversationId}/messages/{messageId}/reaction")
    public MessageResponse removeReaction(@CurrentAccount AuthenticatedUser user, @PathVariable UUID conversationId,
                                          @PathVariable UUID messageId) {
        return conversationService.removeReaction(user, conversationId, messageId);
    }

    /** The caller has seen the messages up to {@code upToSequence}. */
    @PutMapping("/{conversationId}/read-marker")
    public ConversationResponse markRead(@CurrentAccount AuthenticatedUser user, @PathVariable UUID conversationId,
                                         @Valid @RequestBody MarkReadRequest request) {
        return conversationService.markRead(user, conversationId, request);
    }
}
