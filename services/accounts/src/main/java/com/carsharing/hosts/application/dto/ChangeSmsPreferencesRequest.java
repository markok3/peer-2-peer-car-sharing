package com.carsharing.hosts.application.dto;

import jakarta.validation.constraints.NotNull;

/** @param tripUpdates texts about booking requests, instant bookings, cancellations and trip reminders */
public record ChangeSmsPreferencesRequest(@NotNull Boolean tripUpdates) {
}
