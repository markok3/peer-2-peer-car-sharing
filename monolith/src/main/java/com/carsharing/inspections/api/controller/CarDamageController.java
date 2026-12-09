package com.carsharing.inspections.api.controller;

import com.carsharing.inspections.application.dto.CarDamageResponse;
import com.carsharing.inspections.application.dto.RepairDamageRequest;
import com.carsharing.inspections.application.service.ICarDamageService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only: a car's damage register. Known damage is public (renters see it before they book); the history and
 * repairs are for hosts (Spring Security), and {@code CarDamage} checks it is their car.
 */
@RestController
@RequestMapping("/api/v1/car-damages")
@RequiredArgsConstructor
public class CarDamageController {

    private final ICarDamageService damageService;

    @GetMapping
    public List<CarDamageResponse> knownDamage(@RequestParam UUID listingId) {
        return damageService.knownDamageOf(listingId);
    }

    @GetMapping("/history")
    public List<CarDamageResponse> history(@CurrentAccount UUID actor, @RequestParam UUID listingId) {
        return damageService.historyOf(actor, listingId);
    }

    /** The host marks the damage as repaired; it stays in the register (never deleted). */
    @PostMapping("/{damageId}/repair")
    public CarDamageResponse repair(@CurrentAccount UUID actor, @PathVariable UUID damageId,
                                    @Valid @RequestBody(required = false) RepairDamageRequest request) {
        return damageService.repair(actor, damageId, request == null ? new RepairDamageRequest(null) : request);
    }
}
