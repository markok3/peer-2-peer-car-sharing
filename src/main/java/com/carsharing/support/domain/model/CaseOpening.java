package com.carsharing.support.domain.model;

/** A case just opened and the first entry of its thread; the application service saves both. */
public record CaseOpening(SupportCase supportCase, CaseEntry firstEntry) {
}
