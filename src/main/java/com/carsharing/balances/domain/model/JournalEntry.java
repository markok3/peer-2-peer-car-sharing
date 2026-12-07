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

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "postings", schema = "balances", joinColumns = @JoinColumn(name = "entry_id"))
    @OrderColumn(name = "line")
    private List<Posting> postings;

    private JournalEntry(EntryType type, String idempotencyKey, Instant occurredAt, String currency, HostId hostId,
                         BookingId bookingId, UUID tripPaymentId, UUID refundId, UUID earningId,
                         UUID payoutId, List<Posting> postings) {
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
        List<Posting> lines = postings.stream().filter(Objects::nonNull).toList();
        Guard.isTrue(lines.size() >= 2, "a ledger entry needs at least two postings");
        Guard.isTrue(lines.stream().mapToLong(Posting::amountMinor).sum() == 0,
                "the postings of a ledger entry must sum to zero");
        this.postings = new ArrayList<>(lines);
    }

    /** The renter was charged {@code gross}: the platform keeps {@code fee}, the host's pending share is the rest. */
    public static JournalEntry tripCharged(HostId host, BookingId booking, UUID tripPaymentId, UUID earningId,
                                           long gross, long fee, String currency, Instant at) {
        return new JournalEntry(EntryType.TRIP_CHARGED, "trip-charged:" + tripPaymentId, at, currency, host, booking,
                tripPaymentId, null, earningId, null, lines(
                        line(LedgerAccount.PROVIDER_CLEARING, gross),
                        line(LedgerAccount.PLATFORM_FEES, -fee),
                        line(LedgerAccount.hostPending(host), -(gross - fee))));
    }

    /** The host's share {@code net} of a trip became available. */
    public static JournalEntry earningReleased(HostId host, BookingId booking, UUID earningId, long net,
                                               String currency, Instant at) {
        return new JournalEntry(EntryType.EARNING_RELEASED, "earning-released:" + earningId, at, currency, host,
                booking, null, null, earningId, null, lines(
                        line(LedgerAccount.hostPending(host), net),
                        line(LedgerAccount.hostAvailable(host), -net)));
    }

    /**
     * {@code feePart + netPart} went back to the renter: taken back from the platform's fee and the host's share
     * (still pending, or already released when {@code fromAvailable}; after a payout that is the host's debt).
     */
    public static JournalEntry tripRefunded(HostId host, BookingId booking, UUID tripPaymentId, UUID refundId,
                                            UUID earningId, long feePart, long netPart, boolean fromAvailable,
                                            String currency, Instant at) {
        LedgerAccount hostAccount = fromAvailable ? LedgerAccount.hostAvailable(host) : LedgerAccount.hostPending(host);
        return new JournalEntry(EntryType.TRIP_REFUNDED, "trip-refunded:" + refundId, at, currency, host, booking,
                tripPaymentId, refundId, earningId, null, lines(
                        line(LedgerAccount.PLATFORM_FEES, feePart),
                        line(hostAccount, netPart),
                        line(LedgerAccount.PROVIDER_CLEARING, -(feePart + netPart))));
    }

    /** {@code amount} of the host's available balance was sent to their payout account at the provider. */
    public static JournalEntry payoutSent(HostId host, BookingId booking, UUID payoutId, UUID earningId, long amount,
                                          String currency, Instant at) {
        return new JournalEntry(EntryType.PAYOUT_SENT, "payout-sent:" + payoutId, at, currency, host, booking, null,
                null, earningId, payoutId, lines(
                        line(LedgerAccount.hostAvailable(host), amount),
                        line(LedgerAccount.PROVIDER_CLEARING, -amount)));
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
