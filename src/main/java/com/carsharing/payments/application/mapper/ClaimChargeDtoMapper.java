package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.AmountResponse;
import com.carsharing.payments.application.dto.ClaimChargeResponse;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.ClaimCharge;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface ClaimChargeDtoMapper {

    @Mapping(target = "claimId", source = "charge.id.value")
    @Mapping(target = "bookingId", source = "charge.bookingId.value")
    @Mapping(target = "status", source = "charge.status")
    @Mapping(target = "clientToken", source = "clientToken")
    ClaimChargeResponse toResponse(ClaimCharge charge, String clientToken);

    default ClaimChargeResponse toResponse(ClaimCharge charge) {
        return toResponse(charge, null);
    }

    default List<ClaimChargeResponse> toResponses(List<ClaimCharge> charges) {
        return charges.stream().map(this::toResponse).toList();
    }

    default AmountResponse toAmountResponse(Amount amount) {
        return new AmountResponse(amount.major(), amount.currency());
    }

    default ClaimChargeId toClaimChargeId(UUID claimId) {
        return new ClaimChargeId(claimId);
    }
}
