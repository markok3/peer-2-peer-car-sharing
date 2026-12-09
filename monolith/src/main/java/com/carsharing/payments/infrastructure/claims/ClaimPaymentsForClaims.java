package com.carsharing.payments.infrastructure.claims;

import com.carsharing.claims.ClaimPayment;
import com.carsharing.claims.ClaimPayments;
import com.carsharing.payments.application.dto.ClaimChargeResponse;
import com.carsharing.payments.application.service.IClaimChargeService;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Payments answers Claims' port {@link ClaimPayments} (Claims owns the interface). Read only. */
@Component
@RequiredArgsConstructor
public class ClaimPaymentsForClaims implements ClaimPayments {

    private final IClaimChargeService claimCharges;

    @Override
    public Map<UUID, ClaimPayment> paymentsOf(Collection<UUID> claimIds) {
        return claimCharges.chargesOf(claimIds).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> toPayment(entry.getValue())));
    }

    private static ClaimPayment toPayment(ClaimChargeResponse charge) {
        return new ClaimPayment(charge.claimId(), charge.status(), charge.amount().amount(),
                charge.amount().currency(), charge.paidAt(), charge.payBy(), charge.overdue(),
                charge.autoChargeAllowed(), charge.cardLast4(), charge.nextAutomaticChargeAt(), charge.autoAttempts(),
                charge.lastFailure(), charge.escalatedAt(), charge.coveredAt(), charge.fromDeposit().amount(),
                charge.due().amount());
    }
}
