package com.carsharing.payments.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The renter is reminded to pay a damage claim before it is overdue (claims v3).
 *
 * @param payBy               after this, the renter can't book and the card is charged
 * @param autoChargeCardLast4 the card that will be charged automatically; {@code null} when the renter didn't agree
 *                            to automatic charges or has no usable card
 */
@Externalized("carsharing.payments.claim-charges::#{claimId()}")
public record ClaimChargeReminderIssued(UUID eventId, Instant occurredAt, UUID claimId, UUID renterId, String carName,
                                        long amountMinor, String currency, Instant payBy, String autoChargeCardLast4)
        implements DomainEvent {

    public static ClaimChargeReminderIssued of(UUID claimId, UUID renterId, String carName, long amountMinor,
                                               String currency, Instant payBy, String autoChargeCardLast4) {
        return new ClaimChargeReminderIssued(UUID.randomUUID(), Instant.now(), claimId, renterId, carName,
                amountMinor, currency, payBy, autoChargeCardLast4);
    }
}
