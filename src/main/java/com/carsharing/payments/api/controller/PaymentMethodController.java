package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.CardSetupResponse;
import com.carsharing.payments.application.dto.ChangeDefaultPaymentMethodRequest;
import com.carsharing.payments.application.dto.CompleteCardSetupRequest;
import com.carsharing.payments.application.dto.PaymentMethodResponse;
import com.carsharing.payments.application.service.IPaymentMethodService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in renter's saved cards. Only tokens of the realm {@code renters} get in (SecurityConfig); the cards are
 * always the caller's own, so no renter id is ever taken from the request.
 */
@RestController
@RequestMapping("/api/v1/payments/me")
@RequiredArgsConstructor
public class PaymentMethodController {

    private final IPaymentMethodService paymentMethodService;

    @GetMapping("/payment-methods")
    public List<PaymentMethodResponse> list(@CurrentAccount UUID me) {
        return paymentMethodService.listMine(me);
    }

    /** The response holds a client secret for the provider's card fields: never cached. */
    @PostMapping("/card-setups")
    public ResponseEntity<CardSetupResponse> startCardSetup(@CurrentAccount UUID me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(paymentMethodService.startCardSetup(me));
    }

    @PostMapping("/payment-methods")
    public List<PaymentMethodResponse> completeCardSetup(@CurrentAccount UUID me,
                                                         @Valid @RequestBody CompleteCardSetupRequest request) {
        return paymentMethodService.completeCardSetup(me, request);
    }

    @PutMapping("/default-payment-method")
    public List<PaymentMethodResponse> makeDefault(@CurrentAccount UUID me,
                                                   @Valid @RequestBody ChangeDefaultPaymentMethodRequest request) {
        return paymentMethodService.makeDefault(me, request);
    }

    @PostMapping("/payment-methods/{paymentMethodId}/removal")
    public List<PaymentMethodResponse> remove(@CurrentAccount UUID me, @PathVariable UUID paymentMethodId) {
        return paymentMethodService.remove(me, paymentMethodId);
    }
}
