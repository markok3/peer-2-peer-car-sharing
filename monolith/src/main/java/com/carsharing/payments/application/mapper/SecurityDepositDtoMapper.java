package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.AmountResponse;
import com.carsharing.payments.application.dto.SecurityDepositResponse;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.SecurityDeposit;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import org.mapstruct.Mapper;

/** Security deposits (security deposit v1) as the API shows them. */
@Mapper(config = SharedMappingConfig.class)
public interface SecurityDepositDtoMapper {

    default SecurityDepositResponse toResponse(SecurityDeposit deposit, String clientToken, ZoneId zone, Instant now,
                                               Duration renewBefore) {
        String currency = deposit.getAmount().currency();
        return new SecurityDepositResponse(deposit.getId().value(), deposit.getStatus().name(),
                toAmountResponse(deposit.getAmount()), deposit.getCardBrand(), deposit.getCardLast4(),
                deposit.holdFrom(zone), deposit.getHeldAt(), deposit.getHoldExpiresAt(),
                deposit.isRenewalUpToRenter(now, renewBefore), deposit.getLastFailure(), deposit.getReleaseAt(),
                deposit.getClosedAt(), deposit.getClaimId(),
                toAmountResponse(new Amount(deposit.getCapturedMinor(), currency)),
                toAmountResponse(new Amount(deposit.getAppliedMinor(), currency)),
                toAmountResponse(new Amount(deposit.getRefundedMinor(), currency)),
                Objects.isNull(deposit.getRefundStatus()) ? null : deposit.getRefundStatus().name(), clientToken);
    }

    default AmountResponse toAmountResponse(Amount amount) {
        return new AmountResponse(amount.major(), amount.currency());
    }
}
