package com.carsharing.listing.application.dto;

/** An airport hosts may hand cars over at ({@code GET /api/v1/listings/airports}). */
public record AirportResponse(String code, String name, String city, double latitude, double longitude) {
}
