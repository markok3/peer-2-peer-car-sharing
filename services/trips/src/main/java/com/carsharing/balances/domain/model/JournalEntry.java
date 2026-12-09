package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.EntryType;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Aggregate root: one fact of the double-entry ledger (payments plan v3, section 4.1), with its postings.
 * <p>
 * Invariants, checked by the factory: at least two postings, none zero, all in one currency, summing to zero; a
 * unique idempotency key, so the same fact is never booked twice. Entries never change and are never deleted (no
 * soft delete either: a database trigger refuses every UPDATE and DELETE); a mistake is corrected by a new
 * {@code ADJUSTMENT} entry. Not audited by Envers: the ledger is its own history.
 */
@Entity
@Table(name = "journal_entries", schema = "balances")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class JournalEntry extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private JournalEntryId id;

    @Column(updatable = false)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private EntryType type;

    @Column(updatable = false)
    private Instant occurredAt;

    @Column(updatable = false)
    private String currency;

    /** The host the entry concerns, if any. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id", updatable = false))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id", updatable = false))
    private BookingId bookingId;

    /** References into other contexts and this one, for tracing (opaque ids). */
    @Column(updatable = false)
    private UUID tripPaymentId;

    @Column(updatable = false)
    private UUID refundId;

    @Column(updatable = false)
    private UUID earningId;

    @Column(updatable = false)
    private UUID payoutId;

    /**
     * The payment provider's object this fact is about (charge, refund, transfer, dispute or balance transaction;
     * opaque), so reconciliation can match the provider's records; {@code null} for internal facts and for entries
     * booked before slice 6.
     */
    @Column(name = "provider_ref", updatable = false)
    private String providerReference;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "postings", schema = "balances", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "line")
    private List<Posting> postings;

    private JournalEntry(EntryType type, String idempotencyKey, Instant occurredAt, String currency, HostId hostId,
                         BookingId bookingId, UUID tripPaymentId, UUID refundId, UUID earningId,
                         UUID payoutId, String providerReference, List<Posting> postings) {
        this.id = JournalEntryId.newId();
        this.type = Guard.notNull(type, "type");
        this.idempotencyKey = Guard.notBlank(idempotencyKey, "idempotencyKey");
        this.occurredAt = Guard.notNull(occurredAt, "occurredAt");
        this.currency = Currency.getInstance(Guard.notBlank(currency, "currency")).getCurrencyCode();
        this.hostId = hostId;
        this.bookingId = bookingId;
        this.tripPaymentId = tripPaymentId;
        this.refundId = refundId;
        this.earningId = earningId;
        this.payoutId = payoutId;
        this.providerReference = providerReference;
        List<Posting> lines = postings.stream().filter(Objects::nonNull).toList();
        Guard.isTrue(lines.size() >= 2, "a ledger entry needs at least two postings");
        Guard.isTrue(lines.stream().mapToLong(Posting::amountMinor).sum() == 0,
                "the postings of a ledger entry must sum to zero");
        this.postings = new ArrayList<>(lines);
    }

    /** The renter was charged {@code gross}: the platform keeps {@code fee}, the host's pending share is the rest. */
    public static JournalEntry tripCharged(HostId host, BookingId booking, UUID tripPaymentId, UUID earningId,
                                           long gross, long fee, String currency, String charge, Instant at) {
        return new JournalEntry(EntryType.TRIP_CHARGED, "trip-charged:" + tripPaymentId, at, currency, host, booking,
                tripPaymentId, null, earningId, null, charge, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, gross),
                        line(LedgerAccount.PLATFORM_FEES, -fee),
                        line(LedgerAccount.hostPending(host), -(gross - fee))));
    }

    /**
     * Extra mileage v1: a renter paid {@code gross} for a trip's extra kilometres; split like a trip's charge into the
     * platform's fee and the host's pending share.
     */
    public static JournalEntry mileageCharged(HostId host, BookingId booking, UUID earningId, long gross, long fee,
                                              String currency, String charge, Instant at) {
        return new JournalEntry(EntryType.MILEAGE_CHARGED, "mileage-charged:" + booking.value(), at, currency, host,
                booking, null, null, earningId, null, charge, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, gross),
                        line(LedgerAccount.PLATFORM_FEES, -fee),
                        line(LedgerAccount.hostPending(host), -(gross - fee))));
    }

    /**
     * Extra mileage v1: our team decided a disputed mileage charge and part of it went back to the renter; taken back
     * from the fee and the host's share like a trip refund (from the available share once released).
     */
    public static JournalEntry mileageRefunded(HostId host, BookingId booking, UUID earningId, long feePart,
                                               long netPart, boolean fromAvailable, String currency, String refund,
                                               Instant at) {
        LedgerAccount hostAccount = fromAvailable ? LedgerAccount.hostAvailable(host) : LedgerAccount.hostPending(host);
        return new JournalEntry(EntryType.MILEAGE_REFUNDED, "mileage-refunded:" + booking.value(), at, currency, host,
                booking, null, null, earningId, null, refund, lines(
                        line(LedgerAccount.PLATFORM_FEES, feePart),
                        line(hostAccount, netPart),
                        line(LedgerAccount.PROVIDER_CLEARING, -(feePart + netPart))));
    }

    /**
     * A renter paid {@code amount} for a damage claim about the host's car (claims v2): the money is ours at the
     * provider and all of it is the host's, pending until it is released.
     */
    public static JournalEntry claimPaid(HostId host, BookingId booking, UUID claimId, UUID earningId, long amount,
                                         String currency, String charge, Instant at) {
        return new JournalEntry(EntryType.CLAIM_PAID, "claim-paid:" + claimId, at, currency, host, booking, null,
                null, earningId, null, charge, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, amount),
                        line(LedgerAccount.hostPending(host), -amount)));
    }

    /**
     * Claims v3: the renter left a damage claim unpaid, so the platform's protection fund pays the host what the
     * claim decided (no charge at the provider: the transfer comes from the platform's own balance).
     */
    public static JournalEntry claimCovered(HostId host, BookingId booking, UUID claimId, UUID earningId, long amount,
                                            String currency, Instant at) {
        return new JournalEntry(EntryType.CLAIM_COVERED, "claim-covered:" + claimId, at, currency, host, booking,
                null, null, earningId, null, null, lines(
                        line(LedgerAccount.PROTECTION_FUND, amount),
                        line(LedgerAccount.hostPending(host), -amount)));
    }

    /** Claims v3: the renter paid a claim the protection fund had covered; the money goes back to the fund. */
    public static JournalEntry claimRecovered(HostId host, BookingId booking, UUID claimId, UUID earningId,
                                              long amount, String currency, String charge, Instant at) {
        return new JournalEntry(EntryType.CLAIM_RECOVERED, "claim-recovered:" + claimId, at, currency, host,
                booking, null, null, earningId, null, charge, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, amount),
                        line(LedgerAccount.PROTECTION_FUND, -amount)));
    }

    /** A renter's security deposit was taken for a damage claim: held for the renter until the claim is settled. */
    public static JournalEntry depositCaptured(HostId host, BookingId booking, long amount, String currency,
                                               String charge, Instant at) {
        return new JournalEntry(EntryType.DEPOSIT_CAPTURED, "deposit-captured:" + booking.value(), at, currency, host,
                booking, null, null, null, null, charge, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, amount),
                        line(LedgerAccount.RENTER_DEPOSITS, -amount)));
    }

    /** {@code amount} of a taken deposit paid the damage claim: the host's, pending like a trip's share. */
    public static JournalEntry depositApplied(HostId host, BookingId booking, UUID earningId, long amount,
                                              String currency, Instant at) {
        return new JournalEntry(EntryType.DEPOSIT_APPLIED, "deposit-applied:" + booking.value(), at, currency, host,
                booking, null, null, earningId, null, null, lines(
                        line(LedgerAccount.RENTER_DEPOSITS, amount),
                        line(LedgerAccount.hostPending(host), -amount)));
    }

    /** What the claim didn't need of a taken deposit went back to the renter. */
    public static JournalEntry depositRefunded(HostId host, BookingId booking, long amount, String currency,
                                               String refund, Instant at) {
        return new JournalEntry(EntryType.DEPOSIT_REFUNDED, "deposit-refunded:" + booking.value(), at, currency, host,
                booking, null, null, null, null, refund, lines(
                        line(LedgerAccount.RENTER_DEPOSITS, amount),
                        line(LedgerAccount.PROVIDER_CLEARING, -amount)));
    }

    /** The host's share {@code net} of a trip became available. */
    public static JournalEntry earningReleased(HostId host, BookingId booking, UUID earningId, long net,
                                               String currency, Instant at) {
        return new JournalEntry(EntryType.EARNING_RELEASED, "earning-released:" + earningId, at, currency, host,
                booking, null, null, earningId, null, null, lines(
                        line(LedgerAccount.hostPending(host), net),
                        line(LedgerAccount.hostAvailable(host), -net)));
    }

    /**
     * {@code feePart + netPart} went back to the renter: taken back from the platform's fee and the host's share
     * (still pending, or already released when {@code fromAvailable}; after a payout that is the host's debt).
     */
    public static JournalEntry tripRefunded(HostId host, BookingId booking, UUID tripPaymentId, UUID refundId,
                                            UUID earningId, long feePart, long netPart, boolean fromAvailable,
                                            String currency, String refund, Instant at) {
        LedgerAccount hostAccount = fromAvailable ? LedgerAccount.hostAvailable(host) : LedgerAccount.hostPending(host);
        return new JournalEntry(EntryType.TRIP_REFUNDED, "trip-refunded:" + refundId, at, currency, host, booking,
                tripPaymentId, refundId, earningId, null, refund, lines(
                        line(LedgerAccount.PLATFORM_FEES, feePart),
                        line(hostAccount, netPart),
                        line(LedgerAccount.PROVIDER_CLEARING, -(feePart + netPart))));
    }

    /**
     * Everything the renter paid is back, partly as goodwill the platform bore earlier: the rest of the host's
     * earning ({@code feePart + netPart}) goes back, {@code refunded} left the platform's money at the provider now and
     * {@code recovered} (the goodwill) is no longer the platform's loss, since the trip earned nothing after all.
     */
    public static JournalEntry tripRefundedAfterGoodwill(HostId host, BookingId booking, UUID tripPaymentId,
                                                         UUID refundId, UUID earningId, long feePart, long netPart,
                                                         boolean fromAvailable, long refunded, String currency,
                                                         String refund, Instant at) {
        LedgerAccount hostAccount = fromAvailable ? LedgerAccount.hostAvailable(host) : LedgerAccount.hostPending(host);
        return new JournalEntry(EntryType.TRIP_REFUNDED, "trip-refunded:" + refundId, at, currency, host, booking,
                tripPaymentId, refundId, earningId, null, refund, lines(
                        line(LedgerAccount.PLATFORM_FEES, feePart),
                        line(hostAccount, netPart),
                        line(LedgerAccount.PROVIDER_CLEARING, -refunded),
                        line(LedgerAccount.PLATFORM_LOSSES, -(feePart + netPart - refunded))));
    }

    /**
     * Our support team gave {@code amount} back as a gesture (support v6). The platform bears it (decided with the v6
     * plan, like lost disputes): the host's earning doesn't change.
     */
    public static JournalEntry goodwillRefunded(HostId host, BookingId booking, UUID tripPaymentId, UUID refundId,
                                                long amount, String currency, String refund, Instant at) {
        return new JournalEntry(EntryType.GOODWILL_REFUNDED, "goodwill-refunded:" + refundId, at, currency, host,
                booking, tripPaymentId, refundId, null, null, refund, lines(
                        line(LedgerAccount.PLATFORM_LOSSES, amount),
                        line(LedgerAccount.PROVIDER_CLEARING, -amount)));
    }

    /** {@code amount} of the host's available balance was sent to their payout account at the provider. */
    public static JournalEntry payoutSent(HostId host, BookingId booking, UUID payoutId, UUID earningId, long amount,
                                          String currency, String transfer, Instant at) {
        return new JournalEntry(EntryType.PAYOUT_SENT, "payout-sent:" + payoutId, at, currency, host, booking, null,
                null, earningId, payoutId, transfer, lines(
                        line(LedgerAccount.hostAvailable(host), amount),
                        line(LedgerAccount.PROVIDER_CLEARING, -amount)));
    }

    /**
     * A renter's bank disputed {@code amount} of the host's trip and took it from the platform's money at the
     * provider until it decides. Held against the host, which stops their payouts.
     */
    public static JournalEntry disputeOpened(HostId host, BookingId booking, UUID tripPaymentId, UUID disputeId,
                                             UUID earningId, long amount, String currency, String dispute,
                                             Instant at) {
        return new JournalEntry(EntryType.DISPUTE_OPENED, "dispute-opened:" + disputeId, at, currency, host, booking,
                tripPaymentId, null, earningId, null, dispute, lines(
                        line(LedgerAccount.hostDisputed(host), amount),
                        line(LedgerAccount.PROVIDER_CLEARING, -amount)));
    }

    /** The bank decided for us: the disputed money is back at the provider and no longer held against the host. */
    public static JournalEntry disputeWon(HostId host, BookingId booking, UUID tripPaymentId, UUID disputeId,
                                          UUID earningId, long amount, String currency, String dispute, Instant at) {
        return new JournalEntry(EntryType.DISPUTE_WON, "dispute-won:" + disputeId, at, currency, host, booking,
                tripPaymentId, null, earningId, null, dispute, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, amount),
                        line(LedgerAccount.hostDisputed(host), -amount)));
    }

    /**
     * The bank gave {@code amount} back to the renter for good. The platform bears it: the host keeps their share, and
     * the money is no longer held against them.
     */
    public static JournalEntry disputeLost(HostId host, BookingId booking, UUID tripPaymentId, UUID disputeId,
                                           UUID earningId, long amount, String currency, String dispute, Instant at) {
        return new JournalEntry(EntryType.DISPUTE_LOST, "dispute-lost:" + disputeId, at, currency, host, booking,
                tripPaymentId, null, earningId, null, dispute, lines(
                        line(LedgerAccount.PLATFORM_LOSSES, amount),
                        line(LedgerAccount.hostDisputed(host), -amount)));
    }

    /**
     * The payment provider charged the platform {@code fee} for one of its transactions (a negative fee: gave it
     * back), as its records say.
     *
     * @param transaction the provider's record of the transaction
     */
    public static JournalEntry providerFee(String transaction, long fee, String currency, Instant at) {
        return new JournalEntry(EntryType.PROVIDER_FEE, "provider-fee:" + transaction, at, currency, null, null, null,
                null, null, null, transaction, lines(
                        line(LedgerAccount.PROVIDER_FEES, fee),
                        line(LedgerAccount.PROVIDER_CLEARING, -fee)));
    }

    /** The hosts whose accounts this entry moves. */
    public Set<HostId> hosts() {
        return postings.stream().map(Posting::ledgerAccount).flatMap(account -> account.host().stream())
                .collect(Collectors.toSet());
    }

    private static Posting line(LedgerAccount account, long amountMinor) {
        return amountMinor == 0 ? null : Posting.of(account, amountMinor);
    }

    private static List<Posting> lines(Posting... postings) {
        List<Posting> lines = new ArrayList<>();
        for (Posting posting : postings) {
            lines.add(posting);
        }
        return lines;
    }

    @Override
    public JournalEntryId getId() {
        return id;
    }
}
