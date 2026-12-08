package com.carsharing.inspections.api.controller;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import com.carsharing.inspections.application.service.IInspectionStaffService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Back office: inspections and the damage register as evidence (support v6). Staff tokens only, read only. */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class InspectionAdminController {

    private final IInspectionStaffService inspectionStaffService;

    @GetMapping("/trip-inspections/{bookingId}")
    public List<TripInspectionResponse> inspectionsOf(@PathVariable UUID bookingId) {
        return inspectionStaffService.inspectionsOf(bookingId);
    }

    @GetMapping("/car-damages")
    public List<CarDamageResponse> damageHistoryOf(@RequestParam UUID listingId) {
        return inspectionStaffService.damageHistoryOf(listingId);
    }
}
