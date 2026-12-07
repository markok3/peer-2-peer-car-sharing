package com.carsharing.inspections.api.controller;

import com.carsharing.inspections.application.dto.AttachPhotoRequest;
import com.carsharing.inspections.application.dto.ParkingSpotRequest;
import com.carsharing.inspections.application.dto.RecordDashboardRequest;
import com.carsharing.inspections.application.dto.ReportDamageRequest;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import com.carsharing.inspections.application.service.ITripInspectionService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. A trip's inspections live under its booking id; {@code stage} is {@code check-in} or {@code check-out}.
 * Spring Security lets renters and hosts read and only renters change; {@code TripInspection} decides whether this
 * account may. Flow: {@code PUT} opens (or resumes) → one {@code PUT} per step → {@code POST /completion}; then the
 * renter starts ({@code POST /bookings/{id}/trip-start}) or ends ({@code POST /bookings/{id}/completion}) the trip.
 */
@RestController
@RequestMapping("/api/v1/trip-inspections/{bookingId}")
@RequiredArgsConstructor
public class TripInspectionController {

    private final ITripInspectionService inspectionService;

    @GetMapping
    public List<TripInspectionResponse> ofTrip(@CurrentAccount UUID actor, @PathVariable UUID bookingId) {
        return inspectionService.inspectionsOf(actor, bookingId);
    }

    @GetMapping("/{stage}")
    public TripInspectionResponse get(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                      @PathVariable String stage) {
        return inspectionService.get(actor, bookingId, stage);
    }

    /** The renter opens the check-in (from the pick-up day) or the check-out (from the return day). Idempotent. */
    @PutMapping("/{stage}")
    public TripInspectionResponse open(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                       @PathVariable String stage) {
        return inspectionService.open(actor, bookingId, stage);
    }

    /** {@code slot}: {@code front}, {@code left}, {@code back}, {@code right}, {@code interior-front}, {@code interior-back},
     * {@code trunk}. */
    @PutMapping("/{stage}/photos/{slot}")
    public TripInspectionResponse photograph(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                             @PathVariable String stage, @PathVariable String slot,
                                             @Valid @RequestBody AttachPhotoRequest request) {
        return inspectionService.photograph(actor, bookingId, stage, slot, request);
    }

    @PutMapping("/{stage}/dashboard")
    public TripInspectionResponse recordDashboard(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                                  @PathVariable String stage,
                                                  @Valid @RequestBody RecordDashboardRequest request) {
        return inspectionService.recordDashboard(actor, bookingId, stage, request);
    }

    @PutMapping("/{stage}/damage")
    public TripInspectionResponse reportDamage(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                               @PathVariable String stage,
                                               @Valid @RequestBody ReportDamageRequest request) {
        return inspectionService.reportDamage(actor, bookingId, stage, request);
    }

    /** Delivery v1: at the check-out of a delivered trip, where the renter left the car (pin, note, photo). */
    @PutMapping("/{stage}/parking-spot")
    public TripInspectionResponse markParkingSpot(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                                  @PathVariable String stage,
                                                  @Valid @RequestBody ParkingSpotRequest request) {
        return inspectionService.markParkingSpot(actor, bookingId, stage, request);
    }

    @PostMapping("/{stage}/completion")
    public TripInspectionResponse complete(@CurrentAccount UUID actor, @PathVariable UUID bookingId,
                                           @PathVariable String stage) {
        return inspectionService.complete(actor, bookingId, stage);
    }
}
