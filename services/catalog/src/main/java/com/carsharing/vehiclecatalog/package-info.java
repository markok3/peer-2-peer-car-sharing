/**
 * Vehicle catalog: which car makes, models and model years exist, and what a VIN says about a car. Used by the
 * frontend to prefill and search the "Your car" step of listing a car; the host can always change what it suggests.
 * <p>
 * A generic subdomain, like Notifications and Media: stateless (no tables, nothing of anyone's data) and it knows
 * nothing about listings. Nothing depends on it and it depends only on the shared kernel, so it can become its own
 * service or a library unchanged.
 * <p>
 * Sources, behind the port {@code IVehicleDataSource} and {@code ICuratedCatalog}:
 * <ul>
 *   <li>NHTSA vPIC (free, no key): models per make and model year, and VIN decoding. Strong for cars sold in North
 *   America, weak for Europe-only brands and models, and European VINs often do not encode the model year.
 *   Answers are cached in memory.</li>
 *   <li>A curated list shipped with the app ({@code resources/vehiclecatalog/*.csv}): supported makes, European
 *   models with their production years, and the manufacturer codes (WMI) of European makers, to recognise the make
 *   of a VIN vPIC cannot decode.</li>
 * </ul>
 * Only model years from {@value com.carsharing.vehiclecatalog.domain.model.ModelYears#MAX_AGE_YEARS} years ago up
 * to next year are offered: older cars cannot be listed.
 */
@ApplicationModule(displayName = "Vehicle catalog", allowedDependencies = "shared")
package com.carsharing.vehiclecatalog;

import org.springframework.modulith.ApplicationModule;
