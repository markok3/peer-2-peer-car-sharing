package com.carsharing.balances.api.controller;

import com.carsharing.balances.application.service.IPayoutAccountWebhookService;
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
 * Where the payout provider posts its events about payout accounts. Public (no access token): the provider's
 * signature over the raw body is the authentication, checked by the provider adapter before anything is read. Bodies
 * over 256 KB are refused.
 */
@RestController
@RequestMapping("/api/v1/webhooks/payout-accounts")
@RequiredArgsConstructor
public class PayoutAccountWebhookController {

    private static final int MAX_BODY_CHARS = 256 * 1024;

    private final IPayoutAccountWebhookService webhookService;

    @PostMapping
    public ResponseEntity<Void> receive(@RequestHeader Map<String, String> headers, @RequestBody String body) {
        if (body.length() > MAX_BODY_CHARS) {
            return ResponseEntity.badRequest().build();
        }
        Map<String, String> lowerCase = headers.entrySet().stream().collect(Collectors.toMap(
                entry -> entry.getKey().toLowerCase(Locale.ROOT), Map.Entry::getValue, (first, second) -> first));
        webhookService.receive(lowerCase, body);
        return ResponseEntity.ok().build();
    }
}
