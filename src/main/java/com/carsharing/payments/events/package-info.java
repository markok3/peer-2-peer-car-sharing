/**
 * Published language of Payments: events other modules may listen to. They carry our ids and plain values, never a
 * payment provider's names; the only provider ids are opaque references (charge, refund, dispute) that Balances needs
 * to draw payouts on a charge and to reconcile its ledger with the provider's records.
 */
@NamedInterface("events")
package com.carsharing.payments.events;

import org.springframework.modulith.NamedInterface;
