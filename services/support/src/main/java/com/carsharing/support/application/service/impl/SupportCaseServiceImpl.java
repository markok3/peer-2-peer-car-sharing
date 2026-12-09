package com.carsharing.support.application.service.impl;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.support.application.config.SupportProperties;
import com.carsharing.support.application.dto.CaseMessagePageResponse;
import com.carsharing.support.application.dto.CaseMessageResponse;
import com.carsharing.support.application.dto.CaseResponse;
import com.carsharing.support.application.dto.MarkReadRequest;
import com.carsharing.support.application.dto.OpenCaseRequest;
import com.carsharing.support.application.dto.PostMessageRequest;
import com.carsharing.support.application.dto.RateRequest;
import com.carsharing.support.application.dto.UnreadResponse;
import com.carsharing.support.application.mapper.SupportDtoMapper;
import com.carsharing.support.application.port.ICarDirectory;
import com.carsharing.support.application.port.ITripDirectory;
import com.carsharing.support.application.service.ISupportCaseService;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.EntryVisibility;
import com.carsharing.support.domain.exception.SupportCaseNotFoundException;
import com.carsharing.support.domain.exception.CarNotFoundException;
import com.carsharing.support.domain.exception.TripNotFoundException;
import com.carsharing.support.domain.model.CaseEntry;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.CaseOpening;
import com.carsharing.support.domain.model.Requester;
import com.carsharing.support.domain.model.SlaPolicy;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import com.carsharing.support.domain.model.Trip;
import com.carsharing.support.domain.model.ThreadPhotos;
import com.carsharing.support.domain.repository.CaseEntryRepository;
import com.carsharing.support.domain.repository.SupportImageRepository;
import com.carsharing.support.domain.repository.SupportCaseRepository;
import com.carsharing.support.domain.repository.SupportCaseSpecifications;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import com.carsharing.support.domain.model.StandingId;
import com.carsharing.support.domain.repository.RequesterStandingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A renter's or host's support requests (see {@link ISupportCaseService}). Orchestrates; the rules live in
 * {@link SupportCase}. Opening and writing save the case and its new entry together (documented exception to one
 * aggregate per transaction: the locked case numbers the entry).
 */
@Service
@Transactional
@RequiredArgsConstructor
public class SupportCaseServiceImpl implements ISupportCaseService {

    private final SupportCaseRepository cases;
    private final CaseEntryRepository entries;
    private final SupportImageRepository images;
    private final ITripDirectory trips;
    private final ICarDirectory cars;
    private final SupportDtoMapper mapper;
    private final SlaPolicy sla;
    private final SupportProperties properties;
    private final RequesterStandingRepository standings;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<CaseResponse> mine(AuthenticatedUser user) {
        Requester requester = mapper.toRequester(user);
        return mapper.toCaseResponses(cases.findByRequester_KindAndRequester_AccountIdAndInternalFalseOrderByLastActivityAtDesc(
                requester.kind(), requester.accountId()));
    }

    @Override
    public CaseResponse open(AuthenticatedUser user, OpenCaseRequest request) {
        Requester requester = mapper.toRequester(user);
        Optional<Trip> trip = Optional.ofNullable(request.bookingId())
                .map(bookingId -> trips.tripOf(bookingId).orElseThrow(() -> new TripNotFoundException(bookingId)));
        long active = cases.countByRequester_KindAndRequester_AccountIdAndInternalFalseAndStatusIn(requester.kind(),
                requester.accountId(), CaseStatus.ACTIVE);
        Instant now = clock.instant();
        CaseOpening opening = SupportCase.openByRequester(SupportCaseId.newId(), CaseEntryId.newId(), requester,
                request.topic(), request.subject(), trip, mapper.toBody(request.message(), request.photoIds()), active,
                standings.findById(StandingId.of(requester.kind(), requester.accountId())), sla, now, today(now));
        Optional.ofNullable(request.listingId())
                .map(listingId -> cars.carOf(listingId).orElseThrow(() -> new CarNotFoundException(listingId)))
                .ifPresent(opening.supportCase()::aboutCar);
        SupportCase saved = cases.save(opening.supportCase());
        entries.save(opening.firstEntry());
        return mapper.toCaseResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CaseResponse get(AuthenticatedUser user, UUID caseId) {
        return mapper.toCaseResponse(loadOwn(user, caseId));
    }

    @Override
    @Transactional(readOnly = true)
    public CaseMessagePageResponse messages(AuthenticatedUser user, UUID caseId, Long before, Integer limit) {
        SupportCase supportCase = loadOwn(user, caseId);
        int size = Math.clamp(Objects.requireNonNullElse(limit, properties.pageSize()), 1, properties.maxPageSize());
        Limit fetch = Limit.of(size + 1);
        List<CaseEntry> newestFirst = Objects.isNull(before)
                ? entries.findByCaseIdAndVisibilityOrderBySequenceDesc(supportCase.getId(), EntryVisibility.PUBLIC,
                fetch)
                : entries.findByCaseIdAndVisibilityAndSequenceLessThanOrderBySequenceDesc(supportCase.getId(),
                EntryVisibility.PUBLIC, before, fetch);
        boolean hasMore = newestFirst.size() > size;
        List<CaseEntry> page = new ArrayList<>(newestFirst.subList(0, Math.min(size, newestFirst.size())));
        Collections.reverse(page);
        Long oldest = page.isEmpty() ? null : page.getFirst().getSequence();
        return new CaseMessagePageResponse(mapper.toMessages(page, photosOf(supportCase, page)), hasMore, oldest);
    }

    @Override
    public CaseMessageResponse write(AuthenticatedUser user, UUID caseId, PostMessageRequest request) {
        Requester requester = mapper.toRequester(user);
        SupportCaseId id = mapper.toCaseId(caseId);
        SupportCase supportCase = cases.findForPostingById(id).orElseThrow(() -> new SupportCaseNotFoundException(id));
        supportCase.ensureVisibleTo(requester.kind(), requester.accountId());
        CaseEntry entry = supportCase.requesterWrites(CaseEntryId.newId(),
                mapper.toBody(request.text(), request.photoIds()), sla, clock.instant());
        cases.save(supportCase);
        CaseEntry saved = entries.save(entry);
        return mapper.toMessage(saved, photosOf(supportCase, List.of(saved)));
    }

    /** How the photos of these entries show now, from Support's copy of Media's answers. */
    private ThreadPhotos photosOf(SupportCase supportCase, List<CaseEntry> page) {
        return ThreadPhotos.of(images.findByIdIn(ThreadPhotos.idsOf(page)), supportCase.getRequester().kind());
    }

    @Override
    public CaseResponse markRead(AuthenticatedUser user, UUID caseId, MarkReadRequest request) {
        SupportCase supportCase = loadOwn(user, caseId);
        if (supportCase.markReadByRequester(request.upToSequence())) {
            return mapper.toCaseResponse(cases.save(supportCase));
        }
        return mapper.toCaseResponse(supportCase);
    }

    @Override
    public CaseResponse solve(AuthenticatedUser user, UUID caseId) {
        SupportCase supportCase = loadOwn(user, caseId);
        supportCase.solveByRequester(clock.instant());
        return mapper.toCaseResponse(cases.save(supportCase));
    }

    @Override
    public CaseResponse rate(AuthenticatedUser user, UUID caseId, RateRequest request) {
        SupportCase supportCase = loadOwn(user, caseId);
        supportCase.rate(request.rating(), request.comment(), clock.instant());
        return mapper.toCaseResponse(cases.save(supportCase));
    }

    @Override
    @Transactional(readOnly = true)
    public UnreadResponse unread(AuthenticatedUser user) {
        Requester requester = mapper.toRequester(user);
        long count = cases.count(SupportCaseSpecifications.requester(requester.kind(), requester.accountId())
                .and(SupportCaseSpecifications.internal(false))
                .and(SupportCaseSpecifications.unreadByRequester()));
        return new UnreadResponse(count);
    }

    private SupportCase loadOwn(AuthenticatedUser user, UUID caseId) {
        Requester requester = mapper.toRequester(user);
        SupportCaseId id = mapper.toCaseId(caseId);
        SupportCase supportCase = cases.findById(id).orElseThrow(() -> new SupportCaseNotFoundException(id));
        supportCase.ensureVisibleTo(requester.kind(), requester.accountId());
        return supportCase;
    }

    private LocalDate today(Instant now) {
        return LocalDate.ofInstant(now, properties.zone());
    }
}
