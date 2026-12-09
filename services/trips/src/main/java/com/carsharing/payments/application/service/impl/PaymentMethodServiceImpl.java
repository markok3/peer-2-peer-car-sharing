package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.dto.CardSetupResponse;
import com.carsharing.payments.application.dto.ChangeDefaultPaymentMethodRequest;
import com.carsharing.payments.application.dto.CompleteCardSetupRequest;
import com.carsharing.payments.application.dto.PaymentMethodResponse;
import com.carsharing.payments.application.mapper.PaymentMethodDtoMapper;
import com.carsharing.payments.application.port.CardSetup;
import com.carsharing.payments.application.port.ConfirmedCard;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.service.IPaymentMethodService;
import com.carsharing.payments.domain.enums.TripPaymentStatus;
import com.carsharing.payments.domain.exception.PaymentProfileNotFoundException;
import com.carsharing.payments.domain.model.PaymentProfile;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SavedCard;
import com.carsharing.payments.domain.model.SavedCardId;
import com.carsharing.payments.domain.model.TripPayment;
import com.carsharing.payments.domain.repository.PaymentProfileRepository;
import com.carsharing.payments.domain.repository.TripPaymentRepository;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of saved cards. Thin: load the profile, call it, save it. The provider is asked through
 * {@link IPaymentGateway} only; saving a card never trusts what the browser says about it.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class PaymentMethodServiceImpl implements IPaymentMethodService {

    private static final Logger log = LoggerFactory.getLogger(PaymentMethodServiceImpl.class);

    private static final Set<TripPaymentStatus> OPEN_PAYMENTS = Set.of(TripPaymentStatus.AUTHORIZING,
            TripPaymentStatus.ACTION_REQUIRED, TripPaymentStatus.AUTHORIZED);

    private final PaymentProfileRepository profiles;
    private final TripPaymentRepository tripPayments;
    private final IPaymentGateway gateway;
    private final PaymentMethodDtoMapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    @Override
    public List<PaymentMethodResponse> listMine(UUID actor) {
        return profiles.findById(mapper.toRenterId(actor)).map(this::toResponses).orElse(List.of());
    }

    /**
     * The limit is checked and counted before the provider is asked. If saving fails after the provider opened the
     * payer, the next attempt reuses it through the same idempotency key (the provider keeps keys for 24 hours).
     */
    @Override
    public CardSetupResponse startCardSetup(UUID actor) {
        RenterId renterId = mapper.toRenterId(actor);
        PaymentProfile profile = profiles.findById(renterId)
                .orElseGet(() -> PaymentProfile.open(renterId, gateway.openPayer(renterId)));
        profile.startCardSetup(clock.instant());
        PaymentProfile saved = profiles.save(profile);
        CardSetup setup = gateway.startCardSetup(saved.getPayer(), renterId, UUID.randomUUID());
        log.info("Card setup started for renter {}", renterId);
        return new CardSetupResponse(setup.setupId(), setup.clientToken());
    }

    @Override
    public List<PaymentMethodResponse> completeCardSetup(UUID actor, CompleteCardSetupRequest request) {
        PaymentProfile profile = load(mapper.toRenterId(actor));
        ConfirmedCard confirmed = gateway.completeCardSetup(profile.getPayer(), request.setupId());
        SavedCard card = profile.addCard(SavedCardId.newId(), confirmed.card(), confirmed.details(), clock.instant());
        log.info("Card {} saved for renter {}", card.getId(), profile.getId());
        return toResponses(profiles.save(profile));
    }

    @Override
    public List<PaymentMethodResponse> makeDefault(UUID actor, ChangeDefaultPaymentMethodRequest request) {
        PaymentProfile profile = load(mapper.toRenterId(actor));
        profile.makeDefault(mapper.toSavedCardId(request.paymentMethodId()));
        return toResponses(profiles.save(profile));
    }

    @Override
    public List<PaymentMethodResponse> remove(UUID actor, UUID paymentMethodId) {
        PaymentProfile profile = load(mapper.toRenterId(actor));
        profile.removeCard(mapper.toSavedCardId(paymentMethodId), cardsInOpenPayments(profile.getId()),
                clock.instant());
        return toResponses(profiles.save(profile));
    }

    /** Idempotent: forgetting a card the provider already forgot does nothing. */
    @Transactional(readOnly = true)
    @Override
    public void forgetAtProvider(UUID renterId, UUID paymentMethodId) {
        PaymentProfile profile = load(mapper.toRenterId(renterId));
        SavedCard card = profile.card(mapper.toSavedCardId(paymentMethodId));
        if (!card.isActive()) {
            gateway.forgetCard(card.getGatewayReference());
            log.info("Card {} of renter {} forgotten at the provider", card.getId(), renterId);
        }
    }

    /** Cards holding money for a trip that is not charged or released yet. */
    private Set<SavedCardId> cardsInOpenPayments(RenterId renterId) {
        return tripPayments.findByRenterIdAndStatusIn(renterId, OPEN_PAYMENTS).stream()
                .map(TripPayment::getCardId).collect(Collectors.toSet());
    }

    private List<PaymentMethodResponse> toResponses(PaymentProfile profile) {
        return mapper.toResponses(profile.activeCards(), cardsInOpenPayments(profile.getId()));
    }

    private PaymentProfile load(RenterId renterId) {
        return profiles.findById(renterId).orElseThrow(() -> new PaymentProfileNotFoundException(renterId));
    }

}
