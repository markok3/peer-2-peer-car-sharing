package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.SecurityDepositResponse;
import com.carsharing.payments.application.service.ISecurityDepositService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Staff read a trip's security deposit (security deposit v1). STAFF only (SecurityConfig); read only. */
@RestController
@RequestMapping("/api/v1/admin/trip-deposits")
@RequiredArgsConstructor
public class SecurityDepositAdminController {

    private final ISecurityDepositService depositService;

    /** 204 when the trip has no deposit. */
    @GetMapping("/{bookingId}")
    public ResponseEntity<SecurityDepositResponse> get(@PathVariable UUID bookingId) {
        return depositService.forStaff(bookingId)
                .map(deposit -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(deposit))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
