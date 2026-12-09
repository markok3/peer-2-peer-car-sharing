package com.carsharing.booking.application.dto;

import java.math.BigDecimal;

/**
 * Delivery v1: where the host brings the car and collects it, as booked.
 *
 * @param type         ADDRESS or AIRPORT
 * @param airportCode  AIRPORT only
 * @param address      the renter's address, or the airport's name
 * @param distanceKm   ADDRESS only: whole kilometres from the car, rounded up
 * @param feeAmount    in the booking's currency; part of the total price
 * @param handover     AIRPORT only: MEET_AT_ARRIVALS or AIRPORT_CAR_PARK
 * @param instructions AIRPORT only: the host's instructions, once the trip is confirmed
 */
public record DeliveryResponse(String type, String airportCode, String address, double latitude, double longitude,
                               Integer distanceKm, BigDecimal feeAmount, String handover, String instructions) {
}
