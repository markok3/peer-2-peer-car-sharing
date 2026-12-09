/**
 * Damage claims: after a trip, the car's host claims the cost of repairing damage the trip caused, with photos,
 * estimates and the damage the renter reported at return. The renter accepts or disputes the claim; our support team
 * decides disputed claims (and those the renter didn't answer). A claim, its timeline and the decision are kept for
 * good: the car's repair and claim history.
 * <p>
 * Its own bounded context (docs/support/support-system-v6-plan-staff-actions-claims-audit.md, section 6): a claim has
 * its own lifecycle, rules and people (host, renter, staff) and outlives the trip. Downstream of Booking and Trip
 * inspections, asked synchronously (one hop each) through Damage claims' own ports: Booking's open host service
 * {@link com.carsharing.booking.Trips} (the trip, who hosted and rented it, when it ended) and Trip inspections'
 * {@link com.carsharing.inspections.TripDamages} (damage reported in the trip's inspections). Names come from Renters'
 * and Hosts' contact snapshot events (its own copy, migration step 0b). Keeps a local copy of Media's answers
 * about public images (who uploaded them, their URLs) from {@code media :: events}. Own schema {@code claims};
 * publishes {@code DamageClaimFiled}, {@code DamageClaimAnswered}, {@code DamageClaimDecided} and
 * {@code DamageClaimWithdrawn}. Only Notifications listens to them. No money moves yet: settlement is arranged by
 * support (plan section 6, "Money").
 */
@ApplicationModule(
        displayName = "Damage claims",
        allowedDependencies = {"shared", "booking", "inspections", "renters :: events", "hosts :: events",
                "media :: events"}
)
package com.carsharing.claims;

import org.springframework.modulith.ApplicationModule;
