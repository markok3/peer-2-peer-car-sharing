package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.AmountResponse;
import com.carsharing.payments.application.dto.ClaimChargeResponse;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.ClaimCharge;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import com.carsharing.payments.domain.model.ClaimCollectionPolicy;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface ClaimChargeDtoMapper {

    /** Claims v3: where the collection of a charge stands now. */
    record CollectionState(Instant payBy, boolean overdue, Instant nextAutomaticChargeAt) {

        static CollectionState of(ClaimCharge charge, ClaimCollectionPolicy policy, Instant now) {
            return new CollectionState(policy.payBy(charge.getDueSince()), charge.isOverdue(now, policy),
                    charge.nextAutomaticChargeAt(policy));
        }
    }

    @Mapping(target = "claimId", source = "charge.id.value")
    @Mapping(target = "bookingId", source = "charge.bookingId.value")
    @Mapping(target = "status", source = "charge.status")
    @Mapping(target = "clientToken", source = "clientToken")
    @Mapping(target = "payBy", source = "collection.payBy")
    @Mapping(target = "overdue", source = "collection.overdue")
    @Mapping(target = "nextAutomaticChargeAt", source = "collection.nextAutomaticChargeAt")
    @Mapping(target = "fromDeposit",
            expression = "java(toAmountResponse(charge.depositPaid()))")
    @Mapping(target = "due", expression = "java(toAmountResponse(charge.amountDue()))")
    ClaimChargeResponse toResponse(ClaimCharge charge, String clientToken, CollectionState collection);

    default ClaimChargeResponse toResponse(ClaimCharge charge, String clientToken, ClaimCollectionPolicy policy,
                                           Instant now) {
        return toResponse(charge, clientToken, CollectionState.of(charge, policy, now));
    }

    default ClaimChargeResponse toResponse(ClaimCharge charge, ClaimCollectionPolicy policy, Instant now) {
        return toResponse(charge, null, policy, now);
    }

    default List<ClaimChargeResponse> toResponses(List<ClaimCharge> charges, ClaimCollectionPolicy policy,
                                                  Instant now) {
        return charges.stream().map(charge -> toResponse(charge, policy, now)).toList();
    }

    default AmountResponse toAmountResponse(Amount amount) {
        return new AmountResponse(amount.major(), amount.currency());
    }

    default ClaimChargeId toClaimChargeId(UUID claimId) {
        return new ClaimChargeId(claimId);
    }
}
