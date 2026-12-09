package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Currency;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Our copy of one record of the payment provider's balance (a charge, refund, transfer, dispute, fee...), imported by
 * the daily reconciliation. Never changed after import; the provider's id is the primary key, so a record is imported
 * once.
 * <p>
 * Amounts are the provider's, signed from the platform's side: money in positive (a charge), money out negative (a
 * refund, a transfer to a host, a disputed amount). {@code feeMinor} is what the provider kept on top.
 * Persisted in {@code balances.provider_transactions}.
 */
@Entity
@Table(name = "provider_transactions", schema = "balances")
@Audited
@AuditTable(value = "provider_transactions_aud", schema = "balances")
@SQLDelete(sql = "UPDATE balances.provider_transactions SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class ProviderTransaction extends BaseAggregateRoot {

    /** The provider's categories that a ledger fact must match (by the provider object they are about). */
    public static final Set<String> MATCHED_CATEGORIES = Set.of("charge", "refund", "refund_failure", "transfer",
            "transfer_reversal", "dispute", "dispute_reversal");

    @Id
    @Column(name = "id")
    private String id;

    /** The provider object it is about (charge, refund, transfer, dispute), or {@code null}. */
    private String source;

    /** The provider's reporting category, for example {@code charge} or {@code dispute}. */
    private String category;

    private long amountMinor;

    private long feeMinor;

    private String currency;

    /** When the provider recorded it. */
    private Instant occurredAt;

    private Instant importedAt;

    private ProviderTransaction(String id, String source, String category, long amountMinor, long feeMinor,
                                String currency, Instant occurredAt, Instant importedAt) {
        this.id = Guard.notBlank(id, "id");
        Guard.isTrue(id.length() <= 255, "the provider's id is too long");
        this.source = Objects.isNull(source) || source.isBlank() ? null : source;
        this.category = Guard.notBlank(category, "category").toLowerCase(Locale.ROOT);
        this.amountMinor = amountMinor;
        this.feeMinor = feeMinor;
        this.currency = Currency.getInstance(Guard.notBlank(currency, "currency").toUpperCase(Locale.ROOT))
                .getCurrencyCode();
        this.occurredAt = Guard.notNull(occurredAt, "occurredAt");
        this.importedAt = Guard.notNull(importedAt, "importedAt");
    }

    public static ProviderTransaction imported(String id, String source, String category, long amountMinor,
                                               long feeMinor, String currency, Instant occurredAt, Instant now) {
        return new ProviderTransaction(id, source, category, amountMinor, feeMinor, currency, occurredAt, now);
    }

    /** It moves money a ledger fact must account for (by {@link #getSource()}). */
    public boolean mustMatchLedger() {
        return Objects.nonNull(source) && MATCHED_CATEGORIES.contains(category);
    }

    /**
     * What the provider kept for itself: the fee on top of a transaction, or the whole amount of a fee record of its
     * own (a negative amount with no other object, such as the monthly fee for hosts' payout accounts).
     */
    public long providerFeeMinor() {
        boolean ownFee = !MATCHED_CATEGORIES.contains(category) && category.contains("fee") && amountMinor < 0;
        return ownFee ? feeMinor - amountMinor : feeMinor;
    }

    @Override
    public String getId() {
        return id;
    }
}
