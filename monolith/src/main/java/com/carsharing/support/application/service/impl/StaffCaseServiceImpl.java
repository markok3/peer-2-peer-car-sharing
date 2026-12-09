package com.carsharing.support.application.service.impl;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.support.application.config.SupportProperties;
import com.carsharing.support.application.dto.AssignRequest;
import com.carsharing.support.application.dto.CaseTripResponse;
import com.carsharing.support.application.dto.PostMessageRequest;
import com.carsharing.support.application.dto.PriorityRequest;
import com.carsharing.support.application.dto.StaffCaseResponse;
import com.carsharing.support.application.dto.StaffCaseSummaryResponse;
import com.carsharing.support.application.dto.StaffEntryPageResponse;
import com.carsharing.support.application.dto.StaffEntryResponse;
import com.carsharing.support.application.dto.StaffOpenCaseRequest;
import com.carsharing.support.application.dto.StaffReplyRequest;
import com.carsharing.support.application.dto.StatusRequest;
import com.carsharing.support.application.dto.SupportStatsResponse;
import com.carsharing.support.application.enums.CaseQueue;
import com.carsharing.support.application.mapper.SupportDtoMapper;
import com.carsharing.support.application.port.IRequesterDirectory;
import com.carsharing.support.application.port.ICarDirectory;
import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.application.service.IStaffCaseService;
import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.exception.RequesterNotFoundException;
import com.carsharing.support.domain.exception.SupportAgentNotFoundException;
import com.carsharing.support.domain.exception.SupportCaseNotFoundException;
import com.carsharing.support.domain.exception.CarNotFoundException;
import com.carsharing.support.domain.exception.TripNotFoundException;
import com.carsharing.support.domain.model.Assignee;
import com.carsharing.support.domain.model.CaseEntry;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.CaseOpening;
import com.carsharing.support.domain.model.Requester;
import com.carsharing.support.domain.model.SlaPolicy;
import com.carsharing.support.domain.model.SupportAgent;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.model.Trip;
import com.carsharing.support.domain.model.ThreadPhotos;
import com.carsharing.support.domain.repository.CaseEntryRepository;
import com.carsharing.support.domain.repository.SupportImageRepository;
import com.carsharing.support.domain.repository.SupportAgentRepository;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import com.carsharing.support.domain.repository.SupportCaseSpecifications;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import com.carsharing.support.domain.model.StandingId;
import com.carsharing.support.domain.repository.RequesterStandingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff's use cases in the support console (see {@link IStaffCaseService}). Orchestrates; the rules live in
 * {@link SupportCase}. Writing saves the locked case and its new entry together (documented exception, like the
 * requester's side).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class StaffCaseServiceImpl implements IStaffCaseService {

    private static final Sort BY_DUE = Sort.by(Sort.Order.asc("replyDueAt").nullsLast(),
            Sort.Order.desc("lastActivityAt"));
    private static final Sort BY_ACTIVITY = Sort.by(Sort.Order.desc("lastActivityAt"));
    private static final Duration SATISFACTION_WINDOW = Duration.ofDays(30);

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final SupportImageRepository images;
    private final SupportAgentRepository agents;
    private final ITripDirectory trips;
    private final ICarDirectory cars;
    private final IRequesterDirectory requesters;
    private final SupportDtoMapper mapper;
    private final SlaPolicy sla;
    private final SupportProperties properties;
    private final RequesterStandingRepository standings;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<StaffCaseSummaryResponse> queue(AuthenticatedUser agent, CaseQueue queue, RequesterKind requesterKind,
                                                UUID requesterId, UUID listingId, UUID bookingId, UUID claimId) {
        Instant now = clock.instant();
        if (Objects.nonNull(listingId) || Objects.nonNull(bookingId) || Objects.nonNull(claimId)) {
            Specification<SupportCase> about = Specification.allOf(SupportCaseSpecifications.aboutCar(listingId),
                    SupportCaseSpecifications.aboutTrip(bookingId), SupportCaseSpecifications.followingClaim(claimId));
            return mapper.toSummaries(cases.findMatching(about, BY_ACTIVITY, properties.queueLimit()), now);
        }
        if (Objects.nonNull(requesterKind) && Objects.nonNull(requesterId)) {
            return mapper.toSummaries(cases.findMatching(SupportCaseSpecifications.requester(requesterKind, requesterId),
                    BY_ACTIVITY, properties.queueLimit()), now);
        }
        Assignee me = mapper.toActingAgent(agent);
        CaseQueue chosen = Objects.requireNonNullElse(queue, CaseQueue.OPEN);
        Specification<SupportCase> active = SupportCaseSpecifications.statusIn(CaseStatus.ACTIVE);
        Specification<SupportCase> filter = switch (chosen) {
            case MINE -> active.and(SupportCaseSpecifications.assignedTo(me.agentId()));
            case UNASSIGNED -> active.and(SupportCaseSpecifications.unassigned());
            case OPEN -> SupportCaseSpecifications.statusIn(EnumSet.of(CaseStatus.NEW, CaseStatus.OPEN));
            case WAITING -> SupportCaseSpecifications.statusIn(EnumSet.of(CaseStatus.PENDING, CaseStatus.ON_HOLD));
            case SOLVED -> SupportCaseSpecifications.statusIn(EnumSet.of(CaseStatus.SOLVED));
            case CLOSED -> SupportCaseSpecifications.statusIn(EnumSet.of(CaseStatus.CLOSED));
            case INTERNAL -> active.and(SupportCaseSpecifications.internal(true));
        };
        Sort sort = chosen == CaseQueue.SOLVED || chosen == CaseQueue.CLOSED ? BY_ACTIVITY : BY_DUE;
        return mapper.toSummaries(cases.findMatching(filter, sort, properties.queueLimit()), now);
    }

    @Override
    public StaffCaseResponse open(AuthenticatedUser agent, StaffOpenCaseRequest request) {
        Assignee me = mapper.toActingAgent(agent);
        String name = requesters.nameOf(request.requesterKind(), request.requesterId())
                .orElseThrow(() -> new RequesterNotFoundException(request.requesterId()));
        Requester requester = new Requester(request.requesterKind(), request.requesterId(), name);
        Optional<Trip> trip = Optional.ofNullable(request.bookingId())
                .map(bookingId -> trips.tripOf(bookingId).orElseThrow(() -> new TripNotFoundException(bookingId)));
        Instant now = clock.instant();
        CaseOpening opening = SupportCase.openByStaff(SupportCaseId.newId(), CaseEntryId.newId(), requester,
                request.topic(), request.subject(), trip, me, mapper.toBody(request.message(), List.of()),
                standings.findById(StandingId.of(request.requesterKind(), request.requesterId())), now,
                LocalDate.ofInstant(now, properties.zone()));
        Optional.ofNullable(request.listingId())
                .map(listingId -> cars.carOf(listingId).orElseThrow(() -> new CarNotFoundException(listingId)))
                .ifPresent(opening.supportCase()::aboutCar);
        SupportCase saved = cases.save(opening.supportCase());
        entries.save(opening.firstEntry());
        return respond(saved, now);
    }

    @Override
    @Transactional(readOnly = true)
    public StaffCaseResponse get(UUID caseId) {
        return respond(load(caseId), clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public StaffEntryPageResponse entries(UUID caseId, Long before, Integer limit) {
        SupportCase supportCase = load(caseId);
        int size = Math.clamp(Objects.requireNonNullElse(limit, properties.pageSize()), 1, properties.maxPageSize());
        Limit fetch = Limit.of(size + 1);
        List<CaseEntry> newestFirst = Objects.isNull(before)
                ? entries.findByCaseIdOrderBySequenceDesc(supportCase.getId(), fetch)
                : entries.findByCaseIdAndSequenceLessThanOrderBySequenceDesc(supportCase.getId(), before, fetch);
        boolean hasMore = newestFirst.size() > size;
        List<CaseEntry> page = new ArrayList<>(newestFirst.subList(0, Math.min(size, newestFirst.size())));
        Collections.reverse(page);
        Long oldest = page.isEmpty() ? null : page.getFirst().getSequence();
        return new StaffEntryPageResponse(mapper.toEntries(page, photosOf(supportCase, page)), hasMore, oldest);
    }

    @Override
    public StaffEntryResponse reply(AuthenticatedUser agent, UUID caseId, StaffReplyRequest request) {
        Assignee me = mapper.toActingAgent(agent);
        SupportCase supportCase = loadForPosting(caseId);
        CaseEntry entry = supportCase.agentReplies(CaseEntryId.newId(), me,
                mapper.toBody(request.text(), request.photoIds()), request.then(), clock.instant());
        cases.save(supportCase);
        CaseEntry saved = entries.save(entry);
        return mapper.toEntry(saved, photosOf(supportCase, List.of(saved)));
    }

    @Override
    public StaffEntryResponse note(AuthenticatedUser agent, UUID caseId, PostMessageRequest request) {
        Assignee me = mapper.toActingAgent(agent);
        SupportCase supportCase = loadForPosting(caseId);
        CaseEntry entry = supportCase.agentAddsNote(CaseEntryId.newId(), me,
                mapper.toBody(request.text(), request.photoIds()), clock.instant());
        cases.save(supportCase);
        CaseEntry saved = entries.save(entry);
        return mapper.toEntry(saved, photosOf(supportCase, List.of(saved)));
    }

    /** How the photos of these entries show now, from Support's copy of Media's answers. */
    private ThreadPhotos photosOf(SupportCase supportCase, List<CaseEntry> page) {
        return ThreadPhotos.of(images.findByIdIn(ThreadPhotos.idsOf(page)), supportCase.getRequester().kind());
    }

    @Override
    public StaffCaseResponse assign(UUID caseId, AssignRequest request) {
        SupportCase supportCase = load(caseId);
        Assignee assignee = Optional.ofNullable(request.agentId())
                .map(agentId -> agents.findById(mapper.toAgentId(agentId))
                        .orElseThrow(() -> new SupportAgentNotFoundException(agentId)))
                .map(SupportAgent::asAssignee)
                .orElse(null);
        Instant now = clock.instant();
        supportCase.assign(assignee, now);
        return respond(cases.save(supportCase), now);
    }

    @Override
    public StaffCaseResponse reprioritize(UUID caseId, PriorityRequest request) {
        SupportCase supportCase = load(caseId);
        supportCase.reprioritize(request.priority(), sla);
        return respond(cases.save(supportCase), clock.instant());
    }

    @Override
    public StaffCaseResponse setStatus(AuthenticatedUser agent, UUID caseId, StatusRequest request) {
        Assignee me = mapper.toActingAgent(agent);
        SupportCase supportCase = load(caseId);
        Instant now = clock.instant();
        supportCase.setStatusByAgent(request.status(), me, now);
        return respond(cases.save(supportCase), now);
    }

    @Override
    @Transactional(readOnly = true)
    public SupportStatsResponse stats(AuthenticatedUser agent) {
        Assignee me = mapper.toActingAgent(agent);
        Instant now = clock.instant();
        Specification<SupportCase> active = SupportCaseSpecifications.statusIn(CaseStatus.ACTIVE);
        Instant since = now.minus(SATISFACTION_WINDOW);
        long[] ratings = IntStream.rangeClosed(1, 5)
                .mapToLong(stars -> cases.countBySatisfaction_RatingAndSatisfaction_RatedAtAfter(stars, since))
                .toArray();
        long rated = IntStream.range(0, 5).mapToLong(i -> ratings[i]).sum();
        long stars = IntStream.range(0, 5).mapToLong(i -> ratings[i] * (i + 1)).sum();
        Double average = rated == 0 ? null : Math.round(stars * 100.0 / rated) / 100.0;
        return new SupportStatsResponse(
                cases.count(active.and(SupportCaseSpecifications.priority(CasePriority.URGENT))),
                cases.count(active.and(SupportCaseSpecifications.priority(CasePriority.HIGH))),
                cases.count(active.and(SupportCaseSpecifications.priority(CasePriority.NORMAL))),
                cases.count(active.and(SupportCaseSpecifications.priority(CasePriority.LOW))),
                cases.count(active.and(SupportCaseSpecifications.unassigned())),
                cases.count(active.and(SupportCaseSpecifications.replyDueBefore(now))),
                cases.count(SupportCaseSpecifications.statusIn(EnumSet.of(CaseStatus.PENDING, CaseStatus.ON_HOLD))),
                cases.count(active.and(SupportCaseSpecifications.assignedTo(me.agentId()))),
                average, rated);
    }

    private StaffCaseResponse respond(SupportCase supportCase, Instant now) {
        CaseTripResponse current = supportCase.trip()
                .flatMap(trip -> trips.tripOf(trip.bookingId()))
                .map(mapper::toTrip)
                .orElse(null);
        return mapper.toStaffCase(supportCase, current, now);
    }

    private SupportCase load(UUID caseId) {
        SupportCaseId id = mapper.toCaseId(caseId);
        return cases.findById(id).orElseThrow(() -> new SupportCaseNotFoundException(id));
    }

    private SupportCase loadForPosting(UUID caseId) {
        SupportCaseId id = mapper.toCaseId(caseId);
        return cases.findForPostingById(id).orElseThrow(() -> new SupportCaseNotFoundException(id));
    }
}
