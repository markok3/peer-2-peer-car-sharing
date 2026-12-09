package com.carsharing.payments.application.listener;

import com.carsharing.payments.application.service.IPaymentMethodService;
import com.carsharing.payments.events.PaymentMethodRemoved;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Payments' own events. A removed card is forgotten at the provider after the removal committed; a provider error is
 * rethrown, so the event publication registry retries it.
 */
@Component
@RequiredArgsConstructor
public class PaymentMethodsListener {

    private final IPaymentMethodService paymentMethodService;

    @ApplicationModuleListener
    void on(PaymentMethodRemoved event) {
        paymentMethodService.forgetAtProvider(event.renterId(), event.paymentMethodId());
    }
}
