package com.carsharing.messaging.application.dto;

import java.util.UUID;

/** A booking between the two participants: car, pick-up and return day ({@code yyyy-MM-dd}) and its status. */
public record TripReferenceResponse(UUID bookingId, String carName, String startDate, String endDate, String status) {
}
