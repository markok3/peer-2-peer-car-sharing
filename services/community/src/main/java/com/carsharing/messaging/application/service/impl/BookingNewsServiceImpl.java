package com.carsharing.messaging.application.service.impl;

import com.carsharing.messaging.application.dto.BookingNews;
import com.carsharing.messaging.application.mapper.MessagingDtoMapper;
import com.carsharing.messaging.application.port.IParticipantDirectory;
import com.carsharing.messaging.application.service.IBookingNewsService;
import com.carsharing.messaging.domain.model.Conversation;
import com.carsharing.messaging.domain.model.ConversationId;
import com.carsharing.messaging.domain.model.Message;
import com.carsharing.messaging.domain.model.MessageId;
import com.carsharing.messaging.domain.model.Participant;
import com.carsharing.messaging.domain.repository.ConversationRepository;
import com.carsharing.messaging.domain.repository.MessageRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Booking's news in the pair's conversation (see {@link IBookingNewsService}). Idempotent: Booking's event id is
 * stored on the notice, so a redelivered event changes nothing. Opening a conversation asks the account owners for
 * the participants' names (one hop, through {@link IParticipantDirectory}).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class BookingNewsServiceImpl implements IBookingNewsService {

    private static final String RENTER_FALLBACK = "Renter";
    private static final String HOST_FALLBACK = "Host";

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final IParticipantDirectory directory;
    private final MessagingDtoMapper mapper;
    private final Clock clock;

    @Override
    public void record(BookingNews news) {
        if (messages.existsBySourceEventId(news.eventId())) {
            return;
        }
        Instant now = clock.instant();
        Optional<String> renterName = directory.renterName(news.renterId())
                .or(() -> Optional.ofNullable(news.renterFirstName()).filter(name -> !name.isBlank()));
        Optional<String> hostName = directory.hostName(news.hostId());
        Conversation conversation = conversations
                .findForPostingByRenter_AccountIdAndHost_AccountId(news.renterId(), news.hostId())
                .orElseGet(() -> Conversation.start(ConversationId.newId(),
                        Participant.joining(news.renterId(), renterName.orElse(RENTER_FALLBACK)),
                        Participant.joining(news.hostId(), hostName.orElse(HOST_FALLBACK)),
                        now));
        conversation.knowParticipantsAs(renterName, hostName);
        Message notice = conversation.recordBookingNews(MessageId.newId(), news.kind(), mapper.toTripReference(news),
                news.detail(), news.eventId(), now);
        conversations.save(conversation);
        messages.save(notice);
    }
}
