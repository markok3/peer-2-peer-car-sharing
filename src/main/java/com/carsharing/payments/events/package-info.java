/**
 * Published language of Payments: events other modules may listen to. They carry our ids and plain values only,
 * never a payment provider's ids or names.
 */
@NamedInterface("events")
package com.carsharing.payments.events;

import org.springframework.modulith.NamedInterface;
