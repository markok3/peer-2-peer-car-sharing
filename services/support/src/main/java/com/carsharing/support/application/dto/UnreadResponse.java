package com.carsharing.support.application.dto;

/** How many of the caller's requests have a reply they have not read (the badge). */
public record UnreadResponse(long cases) {
}
