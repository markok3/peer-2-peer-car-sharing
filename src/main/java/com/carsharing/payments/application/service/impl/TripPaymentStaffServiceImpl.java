package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.dto.GoodwillRefundRequest;
import com.carsharing.payments.application.dto.StaffTripPaymentResponse;
import com.carsharing.payments.application.mapper.TripPaymentDtoMapper;
import com.carsharing.payments.application.service.ITripPaymentService;
import com.carsharing.payments.application.service.ITripPaymentStaffService;
import com.carsharing.payments.domain.exception.TripPaymentNotFoundException;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.RefundId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Staff use cases on trip payments (support v6). Money moves at the provider outside database transactions, like every
 * refund: the goodwill refund is stored first, then {@link ITripPaymentService#finishPendingRefunds} sends it (the
 * refund's id is the idempotency key) and stores the answer.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TripPaymentStaffServiceImpl implements ITripPaymentStaffService {

    private final TripPaymentRepository payments;
    private final TripPaymentDtoMapper mapper;
    private final ITripPaymentService tripPayments;
    private final PaymentsProperties properties;
    private final TransactionTemplate transactions;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public List<StaffTripPaymentResponse> paymentsOfBooking(UUID bookingId) {
        return payments.findByBookingId(mapper.toBookingId(bookingId)).stream().map(this::respond).toList();
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public StaffTripPaymentResponse refundGoodwill(UUID tripPaymentId, UUID staffId, boolean bySupervisor,
                                                   GoodwillRefundRequest request) {
        TripPaymentId id = mapper.toTripPaymentId(tripPaymentId);
        RefundId refundId = transactions.execute(status -> {
            TripPayment payment = load(id);
            RefundId newId = RefundId.newId();
            payment.refundGoodwill(newId, Amount.of(request.amount(), payment.getAmount().currency()), staffId,
                    bySupervisor, agentLimit(payment), request.note(), request.caseId(), clock.instant());
            payments.save(payment);
            return newId;
        });
        log.info("Trip payment {}: goodwill refund {} of {} asked for by staff {}", id, refundId, request.amount(),
                staffId);
        tripPayments.finishPendingRefunds(tripPaymentId);
        return transactions.execute(status -> respond(load(id)));
    }

    private Amount agentLimit(TripPayment payment) {
        return Amount.of(properties.goodwillAgentLimit(), payment.getAmount().currency());
    }

    private StaffTripPaymentResponse respond(TripPayment payment) {
        Amount limit = agentLimit(payment);
        long agentLeft = Math.max(0, Math.min(limit.minor() - payment.goodwillRefundedMinor(),
                payment.refundableMinor()));
        return mapper.toStaffResponse(payment, new Amount(payment.goodwillRefundedMinor(), limit.currency()),
                new Amount(agentLeft, limit.currency()));
    }

    private TripPayment load(TripPaymentId id) {
        return payments.findById(id).orElseThrow(() -> new TripPaymentNotFoundException(id));
    }
}
