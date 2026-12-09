package com.carsharing.renters.api.controller;

import com.carsharing.renters.application.service.ILicenseCheckService;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Where the ID verification provider posts its decisions. Public (no access token); the provider's signature is
 * the authentication, checked by the provider adapter. The raw body is passed on because the signature covers it.
 */
@RestController
@RequestMapping("/api/v1/webhooks/license-checks")
@RequiredArgsConstructor
public class LicenseCheckWebhookController {

    private final ILicenseCheckService licenseCheckService;

    @PostMapping
    public ResponseEntity<Void> decision(@RequestHeader Map<String, String> headers, @RequestBody String body) {
        Map<String, String> lowerCase = headers.entrySet().stream().collect(Collectors.toMap(
                entry -> entry.getKey().toLowerCase(Locale.ROOT), Map.Entry::getValue, (first, second) -> first));
        licenseCheckService.receiveDecision(lowerCase, body);
        return ResponseEntity.ok().build();
    }
}
