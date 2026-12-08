package com.carsharing.claims.application.mapper;

import com.carsharing.claims.application.dto.ClaimEntryResponse;
import com.carsharing.claims.application.dto.ClaimItemRequest;
import com.carsharing.claims.application.dto.ClaimItemResponse;
import com.carsharing.claims.application.dto.ClaimPhotoResponse;
import com.carsharing.claims.ClaimPayment;
import com.carsharing.claims.application.dto.ClaimPaymentResponse;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.DamagePhotoResponse;
import com.carsharing.claims.application.dto.DecisionResponse;
import com.carsharing.claims.application.dto.RenterAnswerResponse;
import com.carsharing.claims.application.dto.ReportedDamageResponse;
import com.carsharing.claims.domain.enums.ClaimStatus;
import com.carsharing.claims.domain.enums.DecisionReason;
import com.carsharing.claims.domain.enums.EntryAuthor;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.claims.domain.model.BookingId;
import com.carsharing.claims.domain.model.ClaimEntry;
import com.carsharing.claims.domain.model.ClaimId;
import com.carsharing.claims.domain.model.ClaimItem;
import com.carsharing.claims.domain.model.DamageClaim;
import com.carsharing.claims.domain.model.HostId;
import com.carsharing.claims.domain.model.ClaimPhoto;
import com.carsharing.claims.domain.model.ImageId;
import com.carsharing.claims.domain.model.ListingId;
import com.carsharing.claims.domain.model.RenterId;
import com.carsharing.claims.domain.model.ReportedDamage;
import com.carsharing.claims.domain.model.ShownPhoto;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.mapstruct.Mapper;

/**
 * Request DTOs to Damage claims' values, and claims to response DTOs. What each side may see (staff notes, staff
 * names, what they may do now) is decided by {@link DamageClaim}; this only copies it.
 */
@Mapper(config = SharedMappingConfig.class)
public interface ClaimDtoMapper {

    ClaimItem toItem(ClaimItemRequest request);

    List<ClaimItem> toItems(List<ClaimItemRequest> requests);

    /** The claim as this side may see it, with photos as Media's answers known so far show them. */
    default DamageClaimResponse toResponse(DamageClaim claim, Party viewer, Map<UUID, ClaimPhoto> images,
                                           Map<UUID, ClaimPayment> payments, Instant now) {
        boolean staff = viewer == Party.STAFF;
        RenterAnswerResponse answer = Optional.ofNullable(claim.getRenterAnswer())
                .map(given -> new RenterAnswerResponse(given.answer().name(), given.comment(), given.answeredAt()))
                .orElse(null);
        DecisionResponse decision = Optional.ofNullable(claim.getDecision())
                .map(made -> new DecisionResponse(made.outcome().name(), made.approved().amount(), made.reason().name(),
                        made.note(), staff ? made.decidedByName() : null, made.decidedAt()))
                .orElse(null);
        List<ClaimItemResponse> items = claim.getItems().stream()
                .map(item -> new ClaimItemResponse(item.description(), item.estimate(),
                        item.damageIds().stream()
                                .map(claim::damage)
                                .flatMap(Optional::stream)
                                .map(this::toDamageResponse)
                                .toList(),
                        item.photoIds().stream()
                                .map(photo -> toPhotoResponse(claim.photoAsShown(photo, images)))
                                .toList()))
                .toList();
        List<ClaimEntryResponse> entries = claim.entriesSeenBy(viewer).stream()
                .map(entry -> toEntryResponse(entry, staff))
                .toList();
        return new DamageClaimResponse(claim.getId().value(), claim.getBookingId().value(),
                claim.getListingId().value(), claim.getCarName(), claim.getHostId().value(), claim.getHostName(),
                claim.getRenterId().value(), claim.getRenterName(), claim.getTripStartDate(), claim.getTripEndDate(),
                claim.getStatus().name(), claim.getClaimed().amount(), claim.getClaimed().currency(),
                claim.getFiledAt(), claim.getAnswerDueAt(), answer, claim.getInReviewSince(), decision,
                claim.getWithdrawnAt(), claim.owed().map(Money::amount).orElse(null), items, entries, viewer.name(),
                claim.canAnswer(viewer, now), claim.canComment(viewer), claim.canWithdraw(viewer),
                claim.canDecide(viewer), toPaymentResponse(claim, payments));
    }

    default ClaimSummaryResponse toSummary(DamageClaim claim, Map<UUID, ClaimPayment> payments) {
        return new ClaimSummaryResponse(claim.getId().value(), claim.getBookingId().value(),
                claim.getListingId().value(), claim.getCarName(), claim.getHostId().value(), claim.getHostName(),
                claim.getRenterId().value(), claim.getRenterName(), claim.getTripEndDate(), claim.getStatus().name(),
                claim.getClaimed().amount(), claim.owed().map(Money::amount).orElse(null),
                claim.getClaimed().currency(), claim.getItems().size(), claim.getFiledAt(), claim.getAnswerDueAt(),
                claim.getLastActivityAt(), toPaymentResponse(claim, payments));
    }

    /** The renter's payment of the claim as Payments reports it (claims v2); {@code null} while nothing is owed. */
    default ClaimPaymentResponse toPaymentResponse(DamageClaim claim, Map<UUID, ClaimPayment> payments) {
        return Optional.ofNullable(payments.get(claim.getId().value()))
                .map(payment -> new ClaimPaymentResponse(payment.status(), payment.amount(), payment.currency(),
                        payment.paidAt(), payment.payBy(), payment.overdue(), payment.autoChargeAllowed(),
                        payment.cardLast4(), payment.nextAutomaticChargeAt(), payment.autoAttempts(),
                        payment.lastFailure(), payment.escalatedAt(), payment.coveredAt(), payment.fromDeposit(),
                        payment.due()))
                .orElse(null);
    }

    default ReportedDamageResponse toDamageResponse(ReportedDamage damage) {
        return new ReportedDamageResponse(damage.damageId(), damage.stage(), damage.description(),
                damage.photos().stream()
                        .map(photo -> new DamagePhotoResponse(photo.thumbnailUrl(), photo.largeUrl()))
                        .toList(),
                damage.reportedAt(), damage.foundAtReturn());
    }

    default ClaimPhotoResponse toPhotoResponse(ShownPhoto photo) {
        return new ClaimPhotoResponse(photo.imageId(), photo.status().name(), photo.thumbnailUrl(), photo.largeUrl());
    }

    /** Staff members' names are shown to staff only; the host and the renter read "our support team". */
    default ClaimEntryResponse toEntryResponse(ClaimEntry entry, boolean staffViewer) {
        boolean hideName = entry.getAuthor() == EntryAuthor.STAFF && !staffViewer;
        return new ClaimEntryResponse(entry.getId().value(), entry.getSequence(), entry.getAuthor().name(),
                hideName ? null : entry.getAuthorId(), hideName ? null : entry.getAuthorName(), entry.getKind().name(),
                entry.getText(), entry.isInternal(), entry.getPostedAt());
    }

    default DecisionReason toDecisionReason(String reason) {
        return Arrays.stream(DecisionReason.values())
                .filter(value -> value.name().equalsIgnoreCase(reason.strip()))
                .findFirst()
                .orElseThrow(() -> new FieldRuleViolationException("reason", "Unknown reason: " + reason));
    }

    /**
     * A staff filter: {@code ALL} (or nothing), {@code OPEN} (waiting for the renter or for us), {@code DECIDED} (the
     * three decisions) or one status.
     */
    default Set<ClaimStatus> toStatuses(String filter) {
        if (Objects.isNull(filter) || filter.isBlank() || "ALL".equalsIgnoreCase(filter.strip())) {
            return Set.of();
        }
        String value = filter.strip().toUpperCase();
        return switch (value) {
            case "OPEN" -> EnumSet.of(ClaimStatus.FILED, ClaimStatus.IN_REVIEW);
            case "DECIDED" -> EnumSet.of(ClaimStatus.APPROVED, ClaimStatus.PARTLY_APPROVED, ClaimStatus.DENIED);
            default -> Arrays.stream(ClaimStatus.values())
                    .filter(status -> status.name().equals(value))
                    .findFirst()
                    .map(EnumSet::of)
                    .orElseThrow(() -> new FieldRuleViolationException("status", "Unknown status: " + filter));
        };
    }

    default BigDecimal amountOf(Money money) {
        return Objects.isNull(money) ? null : money.amount();
    }

    default ClaimId toClaimId(UUID id) {
        return new ClaimId(id);
    }

    default BookingId toBookingId(UUID id) {
        return new BookingId(id);
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default ImageId toImageId(UUID id) {
        return new ImageId(id);
    }
}
