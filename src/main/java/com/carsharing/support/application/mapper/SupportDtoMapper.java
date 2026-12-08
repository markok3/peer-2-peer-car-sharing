package com.carsharing.support.application.mapper;

import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.enums.AccountKind;
import com.carsharing.support.application.dto.AgentResponse;
import com.carsharing.support.application.dto.CaseMessageResponse;
import com.carsharing.support.application.dto.CasePhotoResponse;
import com.carsharing.support.application.dto.CaseResponse;
import com.carsharing.support.application.dto.CaseListingResponse;
import com.carsharing.support.application.dto.CaseTripResponse;
import com.carsharing.support.application.dto.MacroResponse;
import com.carsharing.support.application.dto.SatisfactionResponse;
import com.carsharing.support.application.dto.StaffCaseResponse;
import com.carsharing.support.application.dto.StaffCaseSummaryResponse;
import com.carsharing.support.application.dto.StaffEntryResponse;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.AgentId;
import com.carsharing.support.domain.model.Assignee;
import com.carsharing.support.domain.model.CaseEntry;
import com.carsharing.support.domain.model.EntryBody;
import com.carsharing.support.domain.model.ShownPhoto;
import com.carsharing.support.domain.model.ThreadPhotos;
import com.carsharing.support.domain.model.CaseListing;
import com.carsharing.support.domain.model.CaseTrip;
import com.carsharing.support.domain.model.MacroId;
import com.carsharing.support.domain.model.Requester;
import com.carsharing.support.domain.model.Satisfaction;
import com.carsharing.support.domain.model.SupportAgent;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.model.SupportMacro;
import com.carsharing.support.domain.model.Trip;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Between Support's request/response records and its domain: cases as the requester sees them (public entries only,
 * agents by first name, on hold shown as open) and as staff see them (everything, with the SLA).
 */
@Mapper(config = SharedMappingConfig.class, imports = {CaseStatus.class, Optional.class, Assignee.class})
public interface SupportDtoMapper {

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "status", expression = "java(supportCase.getStatus() == CaseStatus.ON_HOLD ? CaseStatus.OPEN : supportCase.getStatus())")
    @Mapping(target = "agentFirstName", expression = "java(Optional.ofNullable(supportCase.getAssignee()).map(Assignee::firstName).orElse(null))")
    @Mapping(target = "lastSequence", source = "lastPublicSequence")
    @Mapping(target = "lastReadSequence", source = "requesterLastReadSequence")
    @Mapping(target = "unread", expression = "java(supportCase.hasUnreadReply())")
    @Mapping(target = "canReply", expression = "java(!supportCase.isClosed())")
    @Mapping(target = "canRate", expression = "java(supportCase.getStatus() == CaseStatus.SOLVED)")
    CaseResponse toCaseResponse(SupportCase supportCase);

    default List<CaseResponse> toCaseResponses(List<SupportCase> cases) {
        return cases.stream().map(this::toCaseResponse).toList();
    }

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "author", source = "authorRole")
    @Mapping(target = "authorName", expression = "java(entry.authorNameForRequester())")
    @Mapping(target = "photos", expression = "java(toPhotos(photos.of(entry)))")
    CaseMessageResponse toMessage(CaseEntry entry, @Context ThreadPhotos photos);

    List<CaseMessageResponse> toMessages(List<CaseEntry> entries, @Context ThreadPhotos photos);

    List<CasePhotoResponse> toPhotos(List<ShownPhoto> photos);

    /** What someone wrote: text, their photos or both (the domain checks the rules). */
    default EntryBody toBody(String text, List<UUID> photoIds) {
        return new EntryBody(text, photoIds);
    }

    @Mapping(target = "id", source = "supportCase.id.value")
    @Mapping(target = "requesterKind", source = "supportCase.requester.kind")
    @Mapping(target = "requesterId", source = "supportCase.requester.accountId")
    @Mapping(target = "requesterName", source = "supportCase.requester.displayName")
    @Mapping(target = "requesterAccountState", source = "supportCase.requesterAccountState")
    @Mapping(target = "claimId", source = "supportCase.claimId")
    @Mapping(target = "topic", source = "supportCase.topic")
    @Mapping(target = "subject", source = "supportCase.subject")
    @Mapping(target = "priority", source = "supportCase.priority")
    @Mapping(target = "status", source = "supportCase.status")
    @Mapping(target = "origin", source = "supportCase.origin")
    @Mapping(target = "internal", source = "supportCase.internal")
    @Mapping(target = "assigneeId", source = "supportCase.assignee.agentId")
    @Mapping(target = "assigneeName", source = "supportCase.assignee.name")
    @Mapping(target = "bookingId", source = "supportCase.trip.bookingId")
    @Mapping(target = "listingId", source = "supportCase.listing.listingId")
    @Mapping(target = "listingCarName", source = "supportCase.listing.carName")
    @Mapping(target = "lastPreview", source = "supportCase.lastPreview")
    @Mapping(target = "lastAuthor", source = "supportCase.lastAuthor")
    @Mapping(target = "lastActivityAt", source = "supportCase.lastActivityAt")
    @Mapping(target = "openedAt", source = "supportCase.openedAt")
    @Mapping(target = "replyDueAt", source = "supportCase.replyDueAt")
    @Mapping(target = "breached", expression = "java(supportCase.isBreached(now))")
    @Mapping(target = "satisfactionRating", source = "supportCase.satisfaction.rating")
    StaffCaseSummaryResponse toSummary(SupportCase supportCase, Instant now);

    default List<StaffCaseSummaryResponse> toSummaries(List<SupportCase> cases, Instant now) {
        return cases.stream().map(supportCase -> toSummary(supportCase, now)).toList();
    }

    @Mapping(target = "id", source = "supportCase.id.value")
    @Mapping(target = "requesterKind", source = "supportCase.requester.kind")
    @Mapping(target = "requesterId", source = "supportCase.requester.accountId")
    @Mapping(target = "requesterName", source = "supportCase.requester.displayName")
    @Mapping(target = "requesterAccountState", source = "supportCase.requesterAccountState")
    @Mapping(target = "claimId", source = "supportCase.claimId")
    @Mapping(target = "restrictedBy", source = "supportCase.restrictedBy")
    @Mapping(target = "topic", source = "supportCase.topic")
    @Mapping(target = "subject", source = "supportCase.subject")
    @Mapping(target = "priority", source = "supportCase.priority")
    @Mapping(target = "status", source = "supportCase.status")
    @Mapping(target = "origin", source = "supportCase.origin")
    @Mapping(target = "internal", source = "supportCase.internal")
    @Mapping(target = "assigneeId", source = "supportCase.assignee.agentId")
    @Mapping(target = "assigneeName", source = "supportCase.assignee.name")
    @Mapping(target = "trip", source = "currentTrip")
    @Mapping(target = "tripAsOpened", source = "supportCase.trip")
    @Mapping(target = "listing", source = "supportCase.listing")
    @Mapping(target = "lastPreview", source = "supportCase.lastPreview")
    @Mapping(target = "lastAuthor", source = "supportCase.lastAuthor")
    @Mapping(target = "lastActivityAt", source = "supportCase.lastActivityAt")
    @Mapping(target = "openedAt", source = "supportCase.openedAt")
    @Mapping(target = "awaitingReplySince", source = "supportCase.awaitingReplySince")
    @Mapping(target = "replyDueAt", source = "supportCase.replyDueAt")
    @Mapping(target = "breached", expression = "java(supportCase.isBreached(now))")
    @Mapping(target = "firstRepliedAt", source = "supportCase.firstRepliedAt")
    @Mapping(target = "solvedAt", source = "supportCase.solvedAt")
    @Mapping(target = "closedAt", source = "supportCase.closedAt")
    @Mapping(target = "lastSequence", source = "supportCase.lastSequence")
    @Mapping(target = "requesterRead", expression = "java(!supportCase.hasUnreadReply())")
    @Mapping(target = "satisfaction", source = "supportCase.satisfaction")
    StaffCaseResponse toStaffCase(SupportCase supportCase, CaseTripResponse currentTrip, Instant now);

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "author", source = "authorRole")
    @Mapping(target = "photos", expression = "java(toPhotos(photos.of(entry)))")
    StaffEntryResponse toEntry(CaseEntry entry, @Context ThreadPhotos photos);

    List<StaffEntryResponse> toEntries(List<CaseEntry> entries, @Context ThreadPhotos photos);

    CaseTripResponse toTrip(CaseTrip trip);

    CaseTripResponse toTrip(Trip trip);

    CaseListingResponse toListing(CaseListing listing);

    SatisfactionResponse toSatisfaction(Satisfaction satisfaction);

    @Mapping(target = "id", source = "id.value")
    AgentResponse toAgent(SupportAgent agent);

    List<AgentResponse> toAgents(List<SupportAgent> agents);

    @Mapping(target = "id", source = "id.value")
    MacroResponse toMacro(SupportMacro macro);

    List<MacroResponse> toMacros(List<SupportMacro> macros);

    default SupportCaseId toCaseId(UUID id) {
        return new SupportCaseId(id);
    }

    default AgentId toAgentId(UUID id) {
        return new AgentId(id);
    }

    default MacroId toMacroId(UUID id) {
        return new MacroId(id);
    }

    /** A renter or host calling the requester API; staff have their own console. */
    default Requester toRequester(AuthenticatedUser user) {
        return new Requester(toRequesterKind(user.kind()), user.id(), fullName(user));
    }

    default RequesterKind toRequesterKind(AccountKind kind) {
        return switch (kind) {
            case RENTER -> RequesterKind.RENTER;
            case HOST -> RequesterKind.HOST;
            case STAFF -> throw new ForbiddenOperationException("Staff use the support console");
        };
    }

    /** A staff member acting in the console. */
    default Assignee toActingAgent(AuthenticatedUser user) {
        if (user.kind() != AccountKind.STAFF) {
            throw new ForbiddenOperationException("Only staff work support cases");
        }
        return new Assignee(user.id(), fullName(user));
    }

    private static String fullName(AuthenticatedUser user) {
        String name = String.join(" ", Stream.of(user.firstName(), user.lastName())
                .filter(Objects::nonNull).filter(part -> !part.isBlank()).map(String::strip).toList());
        return name.isBlank() ? Objects.requireNonNullElse(user.email(), "Unknown") : name;
    }
}
