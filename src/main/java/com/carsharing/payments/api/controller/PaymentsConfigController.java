package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.PaymentsConfigResponse;
import com.carsharing.payments.application.service.IPaymentsConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public: which payment provider's card fields the frontend shows. No keys. */
@RestController
@RequestMapping("/api/v1/payments/config")
@RequiredArgsConstructor
public class PaymentsConfigController {

    private final IPaymentsConfigService configService;

    @GetMapping
    public PaymentsConfigResponse config() {
        return configService.config();
    }
}
