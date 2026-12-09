package com.carsharing.payments.domain.repository;

import com.carsharing.payments.domain.enums.RefundStatus;
import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.domain.model.BookingId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.model.TripPaymentId;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Trip payments are never deleted. Saving publishes the payment's events. */
public interface TripPaymentRepository extends Repository<TripPayment, TripPaymentId> {

    TripPayment save(TripPayment payment);

    Optional<TripPayment> findById(TripPaymentId id);

    /** A renter's own payment; someone else's is not found. */
    Optional<TripPayment> findByIdAndRenterId(TripPaymentId id, RenterId renterId);

    Optional<TripPayment> findByHold(GatewayReference hold);

    /** The payment whose charged money this is (what a dispute is about). */
    Optional<TripPayment> findByCharge(GatewayReference charge);

    /** The renter's payments that a booking used (newest first), for the payment history. */
    List<TripPayment> findByRenterIdAndBookingIdIsNotNullOrderByStartedAtDesc(RenterId renterId);

    /** Payments of this renter in these states, to know which cards pay for a trip that is not settled. */
    List<TripPayment> findByRenterIdAndStatusIn(RenterId renterId, Collection<TripPaymentStatus> statuses);

    Optional<TripPayment> findByBookingId(BookingId bookingId);

    /** The renter's own payment for a booking; someone else's is not found. */
    Optional<TripPayment> findByBookingIdAndRenterId(BookingId bookingId, RenterId renterId);

    /** The payment that has this refund at the provider. */
    @Query("select p from TripPayment p join p.refunds r where r.gatewayReference = :refund")
    Optional<TripPayment> findByRefundAtProvider(GatewayReference refund);

    /** Payments with refunds in this state asked for before {@code before} (to finish or re-read them). */
    @Query("select distinct p.id from TripPayment p join p.refunds r where r.status = :status"
            + " and r.requestedAt < :before")
    List<TripPaymentId> findWithRefundsIn(RefundStatus status, Instant before);

    /** Payments in these states that no booking used and that were started before {@code before}. */
    @Query("select p.id from TripPayment p where p.bookingId is null and p.status in :statuses"
            + " and p.startedAt < :before order by p.startedAt")
    List<TripPaymentId> findUnlinked(Collection<TripPaymentStatus> statuses, Instant before);
}
