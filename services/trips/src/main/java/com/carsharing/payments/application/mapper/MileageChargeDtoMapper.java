package com.carsharing.payments.application.mapper;

import com.carsharing.payments.application.dto.AmountResponse;
import com.carsharing.payments.application.dto.MileageChargeResponse;
import com.carsharing.payments.application.dto.StaffMileageChargeResponse;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.MileageCharge;
import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Mapper;

/** Mileage charges (extra mileage v1) to the API's records; whether it can still be disputed depends on now. */
@Mapper(config = SharedMappingConfig.class)
public interface MileageChargeDtoMapper {

    default MileageChargeResponse toResponse(MileageCharge charge, Instant now) {
        String currency = charge.getCurrency();
        MileageChargeResponse.Dispute dispute = Objects.isNull(charge.getDisputeStatus()) ? null
                : new MileageChargeResponse.Dispute(charge.getDisputeStatus().name(), charge.getDisputeReason(),
                        charge.getDisputedAt(), charge.getDecisionNote(), charge.getDecidedAt());
        MileageChargeResponse.Refund refund = Objects.isNull(charge.getRefundStatus()) ? null
                : new MileageChargeResponse.Refund(toAmountResponse(new Amount(charge.getRefundMinor(), currency)),
                        charge.getRefundStatus().name(), charge.getRefundedAt());
        return new MileageChargeResponse(charge.getId().value(), charge.getRenterId().value(),
                charge.getHostId().value(), charge.getCarName(), charge.getStatus().name(),
                charge.getPickUpOdometerKm(), charge.getReturnOdometerKm(), charge.getDrivenKm(),
                charge.getIncludedKm(), charge.getExtraKm(), toAmountResponse(charge.feePerKm()),
                toAmountResponse(charge.amount()), toAmountResponse(new Amount(charge.getOwedMinor(), currency)),
                toAmountResponse(charge.amountDue()), toAmountResponse(new Amount(charge.getPaidMinor(), currency)),
                charge.getCardBrand(), charge.getCardLast4(), charge.getLastFailure(), charge.getOpenedAt(),
                charge.getPaidAt(), charge.isPaid() && charge.isLastAttemptAutomatic(), null,
                charge.isDisputable(now), charge.getDisputeUntil(), dispute, refund);
    }

    default List<MileageChargeResponse> toResponses(List<MileageCharge> charges, Instant now) {
        return charges.stream().map(charge -> toResponse(charge, now)).toList();
    }

    default StaffMileageChargeResponse toStaffResponse(MileageCharge charge, Instant now) {
        return new StaffMileageChargeResponse(toResponse(charge, now), charge.getAttempts(),
                charge.isAutoChargeAllowed(), charge.getDecidedBy(), charge.getRefundFailure());
    }

    default AmountResponse toAmountResponse(Amount amount) {
        return new AmountResponse(amount.major(), amount.currency());
    }

    default MileageChargeId toMileageChargeId(UUID bookingId) {
        return new MileageChargeId(bookingId);
    }
}
