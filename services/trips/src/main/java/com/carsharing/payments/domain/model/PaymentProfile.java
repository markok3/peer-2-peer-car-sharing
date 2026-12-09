package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.exception.CardSetupLimitReachedException;
import com.carsharing.payments.domain.exception.SavedCardNotFoundException;
import com.carsharing.payments.domain.exception.TripPaymentLimitReachedException;
import com.carsharing.payments.events.PaymentMethodAdded;
import com.carsharing.payments.events.PaymentMethodRemoved;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

/**
 * Aggregate root: how a renter pays. One per renter (id = the renter's id), opened the first time they save a card.
 * Holds the renter's payer at the payment provider and their saved cards.
 * <p>
 * Rules:
 * <ul>
 *   <li>At most {@value #MAX_CARD_SETUPS_PER_HOUR} card setups per hour (guards against card testing: trying stolen
 *       card numbers through our form).</li>
 *   <li>At most {@value #MAX_TRIP_PAYMENTS_PER_HOUR} trip payments (holds on the renter's cards) per hour.</li>
 *   <li>At most {@value #MAX_ACTIVE_CARDS} saved cards. The same card (same provider fingerprint) is never saved
 *       twice: saving it again returns the card already saved, so a retried request is harmless.</li>
 *   <li>The first card is the default; removing the default makes the newest other card the default.</li>
 *   <li>A renter only ever pays with their own cards, because cards are looked up inside their own profile
 *       ({@link #cardToPayWith}).</li>
 * </ul>
 * Cards are never deleted: a removed card keeps its row with {@code removedAt}.
 */
@Entity
@Table(name = "payment_profiles", schema = "payments")
@Audited
@AuditTable(value = "payment_profiles_aud", schema = "payments")
@SQLDelete(sql = "UPDATE payments.payment_profiles SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class PaymentProfile extends BaseAggregateRoot {

    public static final int MAX_ACTIVE_CARDS = 10;
    public static final int MAX_CARD_SETUPS_PER_HOUR = 5;
    public static final int MAX_TRIP_PAYMENTS_PER_HOUR = 10;
    private static final Duration SETUP_WINDOW = Duration.ofHours(1);
    private static final Duration PAYMENT_WINDOW = Duration.ofHours(1);

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private RenterId id;

    /** The renter as a payer at the payment provider. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "payer_ref", updatable = false))
    private GatewayReference payer;

    /** Start of the current one-hour window of card setups, and how many were started in it. */
    private Instant setupWindowStartedAt;

    private int setupsInWindow;

    /** Start of the current one-hour window of trip payments, and how many were started in it. */
    private Instant paymentWindowStartedAt;

    private int paymentsInWindow;

    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "renter_id", insertable = false, updatable = false)
    @OrderBy("addedAt")
    @NotAudited
    private List<SavedCard> cards;

    private PaymentProfile(RenterId id, GatewayReference payer) {
        this.id = Guard.notNull(id, "id");
        this.payer = Guard.notNull(payer, "payer");
        this.cards = new ArrayList<>();
    }

    /** The renter's first card setup: they now exist as a payer at the provider. */
    public static PaymentProfile open(RenterId renterId, GatewayReference payer) {
        return new PaymentProfile(renterId, payer);
    }

    /**
     * The renter starts saving a card. Counts toward the hourly limit, which is checked before anything is asked of
     * the provider.
     */
    public void startCardSetup(Instant now) {
        if (Objects.isNull(setupWindowStartedAt) || !now.isBefore(setupWindowStartedAt.plus(SETUP_WINDOW))) {
            this.setupWindowStartedAt = now;
            this.setupsInWindow = 0;
        }
        if (setupsInWindow >= MAX_CARD_SETUPS_PER_HOUR) {
            throw new CardSetupLimitReachedException(setupWindowStartedAt.plus(SETUP_WINDOW));
        }
        this.setupsInWindow++;
    }

    /**
     * Saves a card the provider confirmed for this payer. The same card again returns the saved one unchanged.
     *
     * @return the saved card (new or already there)
     */
    public SavedCard addCard(SavedCardId cardId, GatewayReference cardAtProvider, CardDetails details, Instant now) {
        Optional<SavedCard> same = activeCards().stream()
                .filter(card -> card.getDetails().sameCardAs(details)).findFirst();
        if (same.isPresent()) {
            return same.get();
        }
        if (activeCards().size() >= MAX_ACTIVE_CARDS) {
            throw new BusinessRuleViolationException(
                    "You can save up to %d cards. Remove one first.".formatted(MAX_ACTIVE_CARDS));
        }
        SavedCard card = SavedCard.add(cardId, id, cardAtProvider, details, now);
        if (activeCards().isEmpty()) {
            card.makeDefault();
        }
        cards.add(card);
        registerEvent(PaymentMethodAdded.of(id.value(), cardId.value(), details.brand(), details.last4()));
        return card;
    }

    /** The renter's default card from now on. */
    public void makeDefault(SavedCardId cardId) {
        SavedCard card = activeCard(cardId);
        activeCards().forEach(SavedCard::clearDefault);
        card.makeDefault();
    }

    /**
     * Removes a card. Not a card that pays for a trip that is not settled yet ({@code cardsInOpenPayments}).
     * Removing the default makes the newest other card the default.
     */
    public void removeCard(SavedCardId cardId, Set<SavedCardId> cardsInOpenPayments, Instant now) {
        SavedCard card = activeCard(cardId);
        if (cardsInOpenPayments.contains(cardId)) {
            throw new BusinessRuleViolationException(
                    "This card pays for a trip that isn't finished yet. You can remove it afterwards.");
        }
        boolean wasDefault = card.isDefaultCard();
        card.remove(now);
        if (wasDefault) {
            activeCards().stream().max(Comparator.comparing(SavedCard::getAddedAt)).ifPresent(SavedCard::makeDefault);
        }
        registerEvent(PaymentMethodRemoved.of(id.value(), cardId.value()));
    }

    /**
     * The card the renter wants to pay with, if it is theirs, not removed and not expired.
     */
    public SavedCard cardToPayWith(SavedCardId cardId, YearMonth thisMonth) {
        SavedCard card = activeCard(cardId);
        if (card.getDetails().isExpiredIn(thisMonth)) {
            throw new BusinessRuleViolationException("This card has expired. Choose another card.");
        }
        return card;
    }

    /**
     * The renter starts paying for a trip with one of their cards: the card must be theirs, usable and unexpired,
     * and the trip payment counts toward the hourly limit (each one places a hold on the card).
     *
     * @return the card to pay with
     */
    public SavedCard startTripPayment(SavedCardId cardId, YearMonth thisMonth, Instant now) {
        SavedCard card = cardToPayWith(cardId, thisMonth);
        if (Objects.isNull(paymentWindowStartedAt) || !now.isBefore(paymentWindowStartedAt.plus(PAYMENT_WINDOW))) {
            this.paymentWindowStartedAt = now;
            this.paymentsInWindow = 0;
        }
        if (paymentsInWindow >= MAX_TRIP_PAYMENTS_PER_HOUR) {
            throw new TripPaymentLimitReachedException(paymentWindowStartedAt.plus(PAYMENT_WINDOW));
        }
        this.paymentsInWindow++;
        return card;
    }

    /**
     * Claims v3: the card an overdue damage claim is charged to without the renter: the trip's card while it is saved
     * and unexpired, otherwise their default (or newest) usable card.
     */
    public Optional<SavedCard> cardForAutomaticCharge(SavedCardId tripCard, YearMonth thisMonth) {
        return activeCards().stream()
                .filter(card -> !card.getDetails().isExpiredIn(thisMonth))
                .min(Comparator.comparing((SavedCard card) -> !card.getId().equals(tripCard)));
    }

    /** Any card of this profile, removed ones too (to forget a removed card at the provider). */
    public SavedCard card(SavedCardId cardId) {
        return cards.stream().filter(card -> card.getId().equals(cardId)).findFirst()
                .orElseThrow(() -> new SavedCardNotFoundException(cardId));
    }

    /** Saved cards that can be used, the default first, then the newest. */
    public List<SavedCard> activeCards() {
        return cards.stream().filter(SavedCard::isActive)
                .sorted(Comparator.comparing(SavedCard::isDefaultCard).reversed()
                        .thenComparing(SavedCard::getAddedAt, Comparator.reverseOrder()))
                .toList();
    }

    private SavedCard activeCard(SavedCardId cardId) {
        return activeCards().stream().filter(card -> card.getId().equals(cardId)).findFirst()
                .orElseThrow(() -> new SavedCardNotFoundException(cardId));
    }

    @Override
    public RenterId getId() {
        return id;
    }
}
