package com.carsharing.balances.domain.model;

import com.carsharing.balances.domain.enums.ReconciliationIssueKind;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Value object: one finding of a reconciliation run, inside {@link ReconciliationRun}.
 *
 * @param reference      what it is about: a host balance ({@code <host>/<currency>}) or a provider object
 * @param expectedMinor  what the ledger says (for a rebuilt balance: the ledger's available amount)
 * @param actualMinor    what was found: the provider's amount (for a rebuilt balance: the running total's available
 *                       amount before)
 * @param detail         more, in words for staff
 */
@Embeddable
public record ReconciliationIssue(
        @Enumerated(EnumType.STRING) @Column(name = "kind") ReconciliationIssueKind kind,
        @Column(name = "reference") String reference,
        @Column(name = "expected_minor") long expectedMinor,
        @Column(name = "actual_minor") long actualMinor,
        @Column(name = "currency") String currency,
        @Column(name = "detail") String detail) {
}
