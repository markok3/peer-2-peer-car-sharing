package com.carsharing.claims.application.service.impl;

import com.carsharing.claims.ClaimPayment;
import com.carsharing.claims.ClaimPayments;
import com.carsharing.claims.application.config.ClaimProperties;
import com.carsharing.claims.application.dto.AnswerClaimRequest;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.ClaimTextRequest;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.FileClaimRequest;
import com.carsharing.claims.application.dto.FilingOptionsResponse;
import com.carsharing.claims.application.mapper.ClaimDtoMapper;
import com.carsharing.claims.application.port.IPartyDirectory;
import com.carsharing.claims.application.port.ITripDamageDirectory;
import com.carsharing.claims.application.port.ITripDirectory;
import com.carsharing.claims.application.service.IDamageClaimService;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.claims.domain.exception.DamageClaimNotFoundException;
import com.carsharing.claims.domain.exception.TripNotFoundException;
import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.claims.domain.model.ClaimId;
import com.carsharing.claims.domain.model.ClaimItem;
import com.carsharing.claims.domain.model.DamageClaim;
import com.carsharing.claims.domain.model.HostId;
import com.carsharing.claims.domain.model.ClaimPhoto;
import com.carsharing.claims.domain.model.Trip;
import com.carsharing.claims.domain.repository.DamageClaimRepository;
import com.carsharing.claims.domain.repository.ClaimPhotoRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the trip's host and renter (see {@link IDamageClaimService}). Orchestrates; the rules (who may file,
 * the windows, what can be linked, answering, comments, withdrawal) live in {@link DamageClaim} and {@link Trip}.
 * The trip comes from Booking and its reported damage from Trip inspections, through Damage claims' own ports.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class DamageClaimServiceImpl implements IDamageClaimService {

    private final DamageClaimRepository claims;
    private final ClaimPhotoRepository claimPhotos;
    private final ITripDirectory tripDirectory;
    private final ITripDamageDirectory damageDirectory;
    private final IPartyDirectory partyDirectory;
    private final ClaimDtoMapper mapper;
    private final ClaimPayments payments;
    private final ClaimProperties properties;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public FilingOptionsResponse filingOptions(UUID host, UUID bookingId) {
        Trip trip = tripOf(mapper.toBookingId(bookingId));
        trip.ensureHostedBy(mapper.toHostId(host));
        Instant now = clock.instant();
        Optional<DamageClaim> existing = claims.findByBookingId(trip.bookingId());
        Optional<String> whyNot = existing.isPresent()
                ? Optional.of("You already filed a claim for this trip")
                : trip.whyNoClaim(now, properties.filingWindow(), properties.zone());
        return new FilingOptionsResponse(trip.bookingId().value(), trip.listingId().value(), trip.carName(),
                trip.endDate(), trip.fileClaimBefore(properties.filingWindow(), properties.zone()), whyNot.isEmpty(),
                whyNot.orElse(null), existing.map(claim -> claim.getId().value()).orElse(null),
                properties.currency(),
                damageDirectory.damageReportedIn(trip.bookingId()).stream().map(mapper::toDamageResponse).toList());
    }

    @Override
    public DamageClaimResponse file(UUID host, FileClaimRequest request) {
        BookingId bookingId = mapper.toBookingId(request.bookingId());
        Trip trip = tripOf(bookingId);
        HostId filer = mapper.toHostId(host);
        trip.ensureHostedBy(filer);
        if (claims.existsByBookingId(bookingId)) {
            throw new BusinessRuleViolationException("You already filed a claim for this trip");
        }
        List<ClaimItem> items = mapper.toItems(request.items());
        Set<UUID> photoIds = items.stream().flatMap(item -> item.photoIds().stream()).collect(Collectors.toSet());
        Instant now = clock.instant();
        DamageClaim claim = DamageClaim.file(trip, filer,
                partyDirectory.hostName(trip.hostId().value()).orElse("The host"),
                partyDirectory.renterName(trip.renterId().value()).orElse("The renter"),
                items, damageDirectory.damageReportedIn(bookingId), imagesWithIds(photoIds), properties.currency(),
                properties.rules(), now);
        return toResponse(claims.save(claim), Party.HOST, now);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClaimSummaryResponse> filedBy(UUID host, UUID listingId) {
        HostId hostId = mapper.toHostId(host);
        List<DamageClaim> found = Objects.isNull(listingId)
                ? claims.findTop100ByHostIdOrderByFiledAtDesc(hostId)
                : claims.findTop100ByHostIdAndListingIdOrderByFiledAtDesc(hostId, mapper.toListingId(listingId));
        return summaries(found);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClaimSummaryResponse> about(UUID renter) {
        return summaries(claims.findTop100ByRenterIdOrderByFiledAtDesc(mapper.toRenterId(renter)));
    }

    @Override
    @Transactional(readOnly = true)
    public DamageClaimResponse claim(AuthenticatedUser viewer, UUID claimId) {
        Party party = partyOf(viewer);
        DamageClaim claim = existing(mapper.toClaimId(claimId));
        claim.ensureParticipant(party, viewer.id());
        return toResponse(claim, party, clock.instant());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClaimSummaryResponse> forTrip(AuthenticatedUser viewer, UUID bookingId) {
        Party party = partyOf(viewer);
        List<DamageClaim> found = claims.findByBookingId(mapper.toBookingId(bookingId)).stream().toList();
        found.forEach(claim -> claim.ensureParticipant(party, viewer.id()));
        return summaries(found);
    }

    @Override
    public DamageClaimResponse answer(UUID renter, UUID claimId, AnswerClaimRequest request) {
        DamageClaim claim = lockedForUpdate(mapper.toClaimId(claimId));
        Instant now = clock.instant();
        claim.answer(mapper.toRenterId(renter), request.accept(), request.comment(), now);
        return toResponse(claims.save(claim), Party.RENTER, now);
    }

    @Override
    public DamageClaimResponse comment(AuthenticatedUser author, UUID claimId, ClaimTextRequest request) {
        Party party = partyOf(author);
        DamageClaim claim = lockedForUpdate(mapper.toClaimId(claimId));
        Instant now = clock.instant();
        claim.comment(party, author.id(), request.text(), now);
        return toResponse(claims.save(claim), party, now);
    }

    @Override
    public DamageClaimResponse withdraw(UUID host, UUID claimId) {
        DamageClaim claim = lockedForUpdate(mapper.toClaimId(claimId));
        Instant now = clock.instant();
        claim.withdraw(mapper.toHostId(host), now);
        return toResponse(claims.save(claim), Party.HOST, now);
    }

    private DamageClaimResponse toResponse(DamageClaim claim, Party party, Instant now) {
        return mapper.toResponse(claim, party, byId(imagesWithIds(claim.photoIds())),
                payments.paymentsOf(List.of(claim.getId().value())), now);
    }

    /** Claims with how each one's payment stands, asked from Payments once for all of them. */
    private List<ClaimSummaryResponse> summaries(List<DamageClaim> found) {
        Map<UUID, ClaimPayment> paid = payments.paymentsOf(found.stream().map(claim -> claim.getId().value())
                .toList());
        return found.stream().map(claim -> mapper.toSummary(claim, paid)).toList();
    }

    private Collection<ClaimPhoto> imagesWithIds(Set<UUID> ids) {
        return ids.isEmpty() ? List.of() : claimPhotos.findByIdIn(ids.stream().map(mapper::toImageId).toList());
    }

    private Trip tripOf(BookingId bookingId) {
        return tripDirectory.tripOf(bookingId).orElseThrow(() -> new TripNotFoundException(bookingId));
    }

    private DamageClaim existing(ClaimId id) {
        return claims.findById(id).orElseThrow(() -> new DamageClaimNotFoundException(id));
    }

    private DamageClaim lockedForUpdate(ClaimId id) {
        return claims.findForUpdateById(id).orElseThrow(() -> new DamageClaimNotFoundException(id));
    }

    private static Party partyOf(AuthenticatedUser user) {
        return switch (user.kind()) {
            case RENTER -> Party.RENTER;
            case HOST -> Party.HOST;
            case STAFF -> throw new ForbiddenOperationException("Staff read claims in the staff console");
        };
    }

    /** Media's answers about a claim's photos, by image id. */
    static Map<UUID, ClaimPhoto> byId(Collection<ClaimPhoto> images) {
        return images.stream().collect(Collectors.toMap(image -> image.getId().value(), Function.identity()));
    }
}
