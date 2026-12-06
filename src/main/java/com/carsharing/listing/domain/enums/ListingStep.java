package com.carsharing.listing.domain.enums;

import java.util.EnumSet;
import java.util.Set;

/**
 * The steps of listing a car that belong to the Listing context, in the order the host goes through them.
 * The host's own steps (profile photo, mobile number, driver's license, payout) belong to the Hosts context and are
 * done once per host account, not per car.
 */
public enum ListingStep {
    /** Location, VIN, make, model, year, transmission, odometer and title of the car. */
    CAR,
    /** Why the host shares the car and how often the car is used today. Optional. */
    GOALS,
    /** How many days a month the host wants to share the car. Optional. */
    MONTHLY_TRIPS,
    /** Advance notice, shortest and longest trip, daily price. */
    AVAILABILITY,
    /** Licence plate, body type, fuel, seats, doors, features and description. */
    VEHICLE_DETAILS,
    /** Photos of the car, cover photo first. */
    PHOTOS,
    /** The host commits to the platform's safety and quality standards for this car. */
    SAFETY_STANDARDS;

    /** Steps that must be done before a listing can be published; the others are optional questions. */
    public static final Set<ListingStep> REQUIRED_FOR_PUBLICATION =
            EnumSet.of(CAR, AVAILABILITY, VEHICLE_DETAILS, PHOTOS, SAFETY_STANDARDS);
}
