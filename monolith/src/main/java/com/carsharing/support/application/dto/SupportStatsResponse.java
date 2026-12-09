package com.carsharing.support.application.dto;

/**
 * The console's numbers. Active = not solved or closed. {@code breached}: active cases whose reply is late.
 * {@code satisfactionAverage}: ratings of the last 30 days, {@code null} without any.
 */
public record SupportStatsResponse(long activeUrgent, long activeHigh, long activeNormal, long activeLow,
                                   long unassigned, long breached, long waitingOnRequester, long mine,
                                   Double satisfactionAverage, long satisfactionCount) {
}
