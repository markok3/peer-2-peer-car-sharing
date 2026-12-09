package com.carsharing.claims.application.service.impl;

import com.carsharing.claims.ClaimPayment;
import com.carsharing.claims.ClaimPayments;
import com.carsharing.claims.application.dto.ClaimStatsResponse;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.ClaimTextRequest;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.DecideClaimRequest;
import com.carsharing.claims.application.mapper.ClaimDtoMapper;
import com.carsharing.claims.application.service.IStaffClaimService;
import com.carsharing.claims.domain.enums.ClaimStatus;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.claims.domain.exception.DamageClaimNotFoundException;
import com.carsharing.claims.domain.model.ClaimId;
import com.carsharing.claims.domain.model.DamageClaim;
import com.carsharing.claims.domain.model.ClaimPhoto;
import com.carsharing.claims.domain.repository.DamageClaimRepository;
import com.carsharing.claims.domain.repository.DamageClaimSpecifications;
import com.carsharing.claims.domain.repository.ClaimPhotoRepository;
import com.carsharing.shared.security.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Staff use cases (see {@link IStaffClaimService}). Every staff request is also written to the staff audit log by
 * {@code StaffActionRecorder}; the decision itself lives in {@link DamageClaim}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class StaffClaimServiceImpl implements IStaffClaimService {

    private static final int MAX_RESULTS = 100;

    private final DamageClaimRepository claims;
    private final ClaimPhotoRepository claimPhotos;
    private final ClaimDtoMapper mapper;
    private final ClaimPayments payments;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<ClaimSummaryResponse> search(String status, UUID listingId, UUID hostId, UUID renterId,
                                             UUID bookingId) {
        Set<ClaimStatus> statuses = mapper.toStatuses(status);
        Specification<DamageClaim> filter = Specification.allOf(
                DamageClaimSpecifications.withStatusIn(statuses),
                DamageClaimSpecifications.aboutCar(listingId),
                DamageClaimSpecifications.filedBy(hostId),
                DamageClaimSpecifications.aboutRenter(renterId),
                DamageClaimSpecifications.aboutTrip(bookingId));
        Sort order = statuses.equals(Set.of(ClaimStatus.IN_REVIEW))
                ? Sort.by(Sort.Direction.ASC, "inReviewSince")
                : Sort.by(Sort.Direction.DESC, "lastActivityAt");
        List<DamageClaim> found = claims.findAll(filter, PageRequest.of(0, MAX_RESULTS, order)).getContent();
        Map<UUID, ClaimPayment> paid = payments.paymentsOf(found.stream().map(claim -> claim.getId().value())
                .toList());
        return found.stream().map(claim -> mapper.toSummary(claim, paid)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DamageClaimResponse claim(UUID claimId) {
        return toResponse(existing(mapper.toClaimId(claimId)), clock.instant());
    }

    @Override
    public DamageClaimResponse decide(AuthenticatedUser staff, UUID claimId, DecideClaimRequest request) {
        DamageClaim claim = lockedForUpdate(mapper.toClaimId(claimId));
        Instant now = clock.instant();
        claim.decide(staff.id(), nameOf(staff), request.approvedAmount(), mapper.toDecisionReason(request.reason()),
                request.note(), now);
        return toResponse(claims.save(claim), now);
    }

    @Override
    public DamageClaimResponse note(AuthenticatedUser staff, UUID claimId, ClaimTextRequest request) {
        DamageClaim claim = lockedForUpdate(mapper.toClaimId(claimId));
        Instant now = clock.instant();
        claim.note(staff.id(), nameOf(staff), request.text(), now);
        return toResponse(claims.save(claim), now);
    }

    @Override
    @Transactional(readOnly = true)
    public ClaimStatsResponse stats() {
        return new ClaimStatsResponse(claims.countByStatus(ClaimStatus.IN_REVIEW),
                claims.countByStatus(ClaimStatus.FILED));
    }

    private DamageClaimResponse toResponse(DamageClaim claim, Instant now) {
        List<ClaimPhoto> images = claim.photoIds().isEmpty()
                ? List.of()
                : claimPhotos.findByIdIn(claim.photoIds().stream().map(mapper::toImageId).toList());
        return mapper.toResponse(claim, Party.STAFF, DamageClaimServiceImpl.byId(images),
                payments.paymentsOf(List.of(claim.getId().value())), now);
    }

    private DamageClaim existing(ClaimId id) {
        return claims.findById(id).orElseThrow(() -> new DamageClaimNotFoundException(id));
    }

    private DamageClaim lockedForUpdate(ClaimId id) {
        return claims.findForUpdateById(id).orElseThrow(() -> new DamageClaimNotFoundException(id));
    }

    private static String nameOf(AuthenticatedUser staff) {
        String name = (Objects.requireNonNullElse(staff.firstName(), "") + " "
                + Objects.requireNonNullElse(staff.lastName(), "")).strip();
        return name.isEmpty() ? Objects.requireNonNullElse(staff.email(), "Staff") : name;
    }
}
