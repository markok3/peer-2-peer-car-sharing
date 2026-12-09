package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.DecideMileageDisputeRequest;
import com.carsharing.payments.application.dto.StaffMileageChargeResponse;
import com.carsharing.payments.application.service.IMileageChargeService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Our team's side of charges for extra kilometres (extra mileage v1): the open disputes, one trip's charge, and the
 * decision. Staff tokens only; every call is in the staff audit log.
 */
@RestController
@RequestMapping("/api/v1/admin/mileage-charges")
@RequiredArgsConstructor
public class MileageChargeAdminController {

    private final IMileageChargeService mileageCharges;

    /** Disputes waiting for a decision, oldest first. */
    @GetMapping
    public List<StaffMileageChargeResponse> openDisputes() {
        return mileageCharges.openDisputes();
    }

    @GetMapping("/{bookingId}")
    public StaffMileageChargeResponse ofTrip(@PathVariable UUID bookingId) {
        return mileageCharges.staffGet(bookingId);
    }

    @PostMapping("/{bookingId}/decision")
    public StaffMileageChargeResponse decide(@PathVariable UUID bookingId, @CurrentAccount UUID staff,
                                             @Valid @RequestBody DecideMileageDisputeRequest request) {
        return mileageCharges.decide(staff, bookingId, request);
    }
}
