/**
 * Support: renters and hosts ask for help inside the app and staff answer them (docs/support/support-system-v2-plan-in-app-messaging.md).
 * <p>
 * A {@code SupportCase} is one matter support handles: its requester (a renter or a host account), topic, subject,
 * optionally the trip it is about, a priority set by rules, a status (new, open, pending, on hold, solved, closed), an
 * assignee and a thread of {@code CaseEntry}s (the requester's messages, agents' public replies, internal notes and
 * system lines). Staff work cases in the console (staff realm): queues by SLA, replies, notes, macros. Cases are also
 * opened by the system, staff only, when money goes wrong elsewhere (a refund or payout that failed, a bank dispute).
 * <p>
 * Asks Booking's open host service {@link com.carsharing.booking.Trips} for a case's trip, Listing's
 * {@link com.carsharing.listing.ListedCars} for a case's car (support v6) and the open host services
 * {@link com.carsharing.renters.RenterContacts} and {@link com.carsharing.hosts.HostContacts} for names (synchronous
 * queries, one hop, each through Support's own port); listens to Payments' and Balances' events (internal cases) and
 * to Renters' and Hosts' suspended and closed accounts. It never changes another module: money and account actions
 * stay with their owners. Own schema {@code support}; publishes {@code SupportCaseOpened}, {@code SupportReplyPosted},
 * {@code SupportCaseSolved} and {@code SupportReplyOverdue}, which only Notifications listens to, and the open host
 * service {@link com.carsharing.support.AgentContacts}. Built to become a separate app: everything it needs from
 * others is a port or an event.
 */
@ApplicationModule(
        displayName = "Support",
        allowedDependencies = {"shared", "booking", "listing", "renters", "renters :: events", "hosts", "hosts :: events",
                "payments :: events", "balances :: events", "claims :: events", "media :: events"}
)
package com.carsharing.support;

import org.springframework.modulith.ApplicationModule;
