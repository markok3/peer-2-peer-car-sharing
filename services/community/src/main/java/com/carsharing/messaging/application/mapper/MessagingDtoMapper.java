package com.carsharing.messaging.application.mapper;

import com.carsharing.messaging.application.dto.BookingNews;
import com.carsharing.messaging.application.dto.ConversationResponse;
import com.carsharing.messaging.application.dto.MessagePhotoResponse;
import com.carsharing.messaging.application.dto.MessageResponse;
import com.carsharing.messaging.application.dto.ParticipantResponse;
import com.carsharing.messaging.application.dto.PresenceResponse;
import com.carsharing.messaging.application.dto.ReactionResponse;
import com.carsharing.messaging.application.dto.ReadMarkerResponse;
import com.carsharing.messaging.application.dto.TripReferenceResponse;
import com.carsharing.messaging.application.port.PresenceStatus;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.messaging.domain.model.Conversation;
import com.carsharing.messaging.domain.model.ConversationId;
import com.carsharing.messaging.domain.model.ImageId;
import com.carsharing.messaging.domain.model.Message;
import com.carsharing.messaging.domain.model.MessageId;
import com.carsharing.messaging.domain.model.Participant;
import com.carsharing.messaging.domain.model.ParticipantImage;
import com.carsharing.messaging.domain.model.Reaction;
import com.carsharing.messaging.domain.model.ShownPhoto;
import com.carsharing.messaging.domain.model.TripReference;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.shared.security.AuthenticatedUser;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface MessagingDtoMapper {

    @Mapping(target = "id", source = "conversation.id.value")
    @Mapping(target = "myRole", source = "viewer")
    @Mapping(target = "counterpart", expression = "java(toParticipant(conversation.participant(viewer.counterpart()), viewer.counterpart(), counterpartPresence, counterpartPhotoUrl))")
    @Mapping(target = "myLastReadSequence", expression = "java(conversation.participant(viewer).lastReadSequence())")
    @Mapping(target = "lastSequence", source = "conversation.lastSequence")
    @Mapping(target = "unreadCount", expression = "java(conversation.unreadFor(viewer))")
    @Mapping(target = "lastMessagePreview", source = "conversation.lastMessagePreview")
    @Mapping(target = "lastMessageSender", source = "conversation.lastMessageSender")
    @Mapping(target = "lastActivityAt", source = "conversation.lastActivityAt")
    @Mapping(target = "latestTrip", expression = "java(toTrip(conversation.latestTrip().orElse(null)))")
    @Mapping(target = "trips", source = "conversation.trips")
    ConversationResponse toResponse(Conversation conversation, ParticipantRole viewer,
                                    PresenceStatus counterpartPresence, String counterpartPhotoUrl);

    @Mapping(target = "role", source = "role")
    @Mapping(target = "accountId", source = "participant.accountId")
    @Mapping(target = "name", source = "participant.displayName")
    @Mapping(target = "online", source = "presence.online")
    @Mapping(target = "lastSeenAt", source = "presence.lastSeenAt")
    @Mapping(target = "lastReadSequence", source = "participant.lastReadSequence")
    @Mapping(target = "photoUrl", source = "photoUrl")
    ParticipantResponse toParticipant(Participant participant, ParticipantRole role, PresenceStatus presence,
                                      String photoUrl);

    TripReferenceResponse toTrip(TripReference trip);

    List<TripReferenceResponse> toTrips(List<TripReference> trips);

    @Mapping(target = "id", source = "message.id.value")
    @Mapping(target = "conversationId", source = "message.conversationId.value")
    @Mapping(target = "sequence", source = "message.sequence")
    @Mapping(target = "senderRole", source = "message.senderRole")
    @Mapping(target = "kind", expression = "java(message.isNotice() ? \"NOTICE\" : \"TEXT\")")
    @Mapping(target = "noticeKind", source = "message.noticeKind")
    @Mapping(target = "text", expression = "java(message.textFor(viewer))")
    @Mapping(target = "photos", expression = "java(toPhotos(message.photosAsShown(images)))")
    @Mapping(target = "bookingId", source = "message.bookingId")
    @Mapping(target = "sentAt", source = "message.sentAt")
    @Mapping(target = "reactions", source = "message.reactions")
    MessageResponse toResponse(Message message, ParticipantRole viewer, @Context Collection<ParticipantImage> images);

    ReactionResponse toReaction(Reaction reaction);

    @Mapping(target = "thumbnailUrl", source = "urls.thumbnailUrl")
    @Mapping(target = "smallUrl", source = "urls.smallUrl")
    @Mapping(target = "mediumUrl", source = "urls.mediumUrl")
    @Mapping(target = "largeUrl", source = "urls.largeUrl")
    MessagePhotoResponse toPhoto(ShownPhoto photo);

    List<MessagePhotoResponse> toPhotos(List<ShownPhoto> photos);

    default List<ImageId> toImageIds(List<UUID> ids) {
        return Objects.requireNonNullElse(ids, List.<UUID>of()).stream().map(ImageId::new).toList();
    }

    @Mapping(target = "role", source = "role")
    @Mapping(target = "accountId", source = "accountId")
    @Mapping(target = "online", source = "status.online")
    @Mapping(target = "lastSeenAt", source = "status.lastSeenAt")
    PresenceResponse toPresence(ParticipantRole role, UUID accountId, PresenceStatus status);

    ReadMarkerResponse toReadMarker(UUID conversationId, String role, long upToSequence);

    @Mapping(target = "status", source = "tripStatus")
    @Mapping(target = "startDate", source = "startDate")
    @Mapping(target = "endDate", source = "endDate")
    TripReference toTripReference(BookingNews news);

    default List<MessageResponse> toResponses(List<Message> messages, ParticipantRole viewer,
                                              Collection<ParticipantImage> images) {
        return messages.stream().map(message -> toResponse(message, viewer, images)).toList();
    }

    default String toIsoDay(LocalDate day) {
        return Objects.isNull(day) ? null : day.toString();
    }

    default ConversationId toConversationId(UUID id) {
        return new ConversationId(id);
    }

    default MessageId toMessageId(UUID id) {
        return new MessageId(id);
    }

    /** Only renters and hosts take part in conversations; a staff login is refused. */
    default Actor toActor(AuthenticatedUser user) {
        return switch (user.kind()) {
            case RENTER -> new Actor(ParticipantRole.RENTER, user.id());
            case HOST -> new Actor(ParticipantRole.HOST, user.id());
            case STAFF -> throw new ForbiddenOperationException("Staff accounts don't take part in conversations");
        };
    }
}
