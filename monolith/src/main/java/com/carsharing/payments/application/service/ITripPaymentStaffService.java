package com.carsharing.payments.application.service;

import com.carsharing.payments.application.dto.GoodwillRefundRequest;
import com.carsharing.payments.application.dto.StaffTripPaymentResponse;
import java.util.List;
import java.util.UUID;

/** Staff work with trip payments (support v6): read a trip's payment and give goodwill refunds. */
public interface ITripPaymentStaffService {

    /** The payments a booking was placed with (one, or none for bookings from before payments). */
    List<StaffTripPaymentResponse> paymentsOfBooking(UUID bookingId);

    /** Asks for the goodwill refund, then sends it to the provider outside any transaction. */
    StaffTripPaymentResponse refundGoodwill(UUID tripPaymentId, UUID staffId, boolean bySupervisor,
                                            GoodwillRefundRequest request);
}
