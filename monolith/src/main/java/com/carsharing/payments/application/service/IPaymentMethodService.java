package com.carsharing.payments.application.service;

import com.carsharing.payments.application.dto.CardSetupResponse;
import com.carsharing.payments.application.dto.ChangeDefaultPaymentMethodRequest;
import com.carsharing.payments.application.dto.CompleteCardSetupRequest;
import com.carsharing.payments.application.dto.PaymentMethodResponse;
import java.util.List;
import java.util.UUID;

/** The renter's saved cards. {@code actor} is always the calling renter (from the access token). */
public interface IPaymentMethodService {

    List<PaymentMethodResponse> listMine(UUID actor);

    /** Opens the renter's payment profile the first time, then starts a card setup at the provider. */
    CardSetupResponse startCardSetup(UUID actor);

    /** Reads the confirmed setup back from the provider and saves the card. Returns all cards. */
    List<PaymentMethodResponse> completeCardSetup(UUID actor, CompleteCardSetupRequest request);

    List<PaymentMethodResponse> makeDefault(UUID actor, ChangeDefaultPaymentMethodRequest request);

    List<PaymentMethodResponse> remove(UUID actor, UUID paymentMethodId);

    /** After a card was removed: the provider forgets it (from Payments' own {@code PaymentMethodRemoved}). */
    void forgetAtProvider(UUID renterId, UUID paymentMethodId);
}
