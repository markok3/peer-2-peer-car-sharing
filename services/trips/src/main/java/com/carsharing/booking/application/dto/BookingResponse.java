package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A booking as its renter and its host see it. The car fields are the car as it was when the renter booked;
 * they and the other plan v5 fields are {@code null} on older bookings.
 *
 * @param endDate                the return day (moved forward when the host accepted an early return)
 * @param days                   days from pick-up to return; with an early return fewer than were paid for
 * @param tripPriceAmount        the days alone: the total without the delivery fee
 * @param pickupAddress          shown once the booking is confirmed; {@code null} for delivered trips
 * @param pickupSpot             the host's pin and instructions, shown once the booking is confirmed; {@code null}
 *                               before that, on delivered trips and on trips booked before map location v1
 * @param delivery               delivery v1: where the host brings the car and its fee; {@code null} for pick-up
 * @param responseDeadline       requests only: when the request expires unless the host answers
 * @param cancelledBy            cancelled bookings only: RENTER, HOST or SUPPORT (our team, support v6)
 * @param overlapsPendingRequest hosts' lists only: another request for this car asks for some of the same days
 * @param hostFirstName          the host's first name, {@code null} until Booking has heard of the host's profile
 * @param hostPhotoUrl           the host's profile photo thumbnail, {@code null} when the host has none
 * @param earlyReturn            the renter's latest request to return early, {@code null} if they never asked
 * @param securityDepositAmount  security deposit v1: what the renter leaves on their card during the trip, in the
 *                               total's currency; {@code null} for none
 * @param mileage                extra mileage v1: the trip's kilometre allowance and, once ended, how far it went;
 *                               {@code null} for unlimited kilometres before the trip ended
 */
public record BookingResponse(
        UUID id,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        long days,
        BigDecimal totalPriceAmount,
        BigDecimal tripPriceAmount,
        String totalPriceCurrency,
        BigDecimal dailyPriceAmount,
        String status,
        String bookingMode,
        Instant placedAt,
        Instant responseDeadline,
        String declineReason,
        String declineMessage,
        String carName,
        String thumbnailUrl,
        String city,
        String pickupAddress,
        PickupSpotResponse pickupSpot,
        DeliveryResponse delivery,
        String renterFirstName,
        String cancelledBy,
        Instant cancelledAt,
        String cancelReason,
        String cancelMessage,
        boolean overlapsPendingRequest,
        String hostFirstName,
        String hostPhotoUrl,
        EarlyReturnResponse earlyReturn,
        BigDecimal securityDepositAmount,
        MileageResponse mileage
) {

    public BookingResponse withHost(String firstName, String photoUrl) {
        return new BookingResponse(id, listingId, renterId, hostId, startDate, endDate, days, totalPriceAmount,
                tripPriceAmount, totalPriceCurrency, dailyPriceAmount, status, bookingMode, placedAt, responseDeadline,
                declineReason, declineMessage, carName, thumbnailUrl, city, pickupAddress, pickupSpot, delivery,
                renterFirstName, cancelledBy, cancelledAt,
                cancelReason, cancelMessage, overlapsPendingRequest, firstName, photoUrl, earlyReturn,
                securityDepositAmount, mileage);
    }
}
