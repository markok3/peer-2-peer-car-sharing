package com.carsharing.claims.application.dto;

/** A processed photo of reported damage. */
public record DamagePhotoResponse(String thumbnailUrl, String largeUrl) {
}
