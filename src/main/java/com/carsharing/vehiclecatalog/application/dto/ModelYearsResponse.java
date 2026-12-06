package com.carsharing.vehiclecatalog.application.dto;

/** The model years hosts can choose from (cars at most 20 years old). */
public record ModelYearsResponse(int from, int to) {
}
