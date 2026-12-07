/**
 * Support: renters and hosts ask for help inside the app and staff answer them (docs/support/support-system-v2-plan-in-app-messaging.md).
 * <p>
 * A {@code SupportCase} is one matter support handles: its requester (a renter or a host account), topic, subject,
 * optionally the trip it is about, a priority set by rules, a status (new, open, pending, on hold, solved, closed), an
 * assignee and a thread of {@code CaseEntry}s (the requester's messages, agents' public replies, internal notes and
 * system lines). Staff work cases in the console (staff realm): queues by SLA, replies, notes, macros. Cases are also
 * opened by the system, staff only, when money goes wrong elsewhere (a refund or payout that failed, a bank dispute).
 * <p>
 * Asks Booking's open host service {@link com.carsharing.booking.Trips} for a case's trip and the open host services
 * {@link com.carsharing.renters.RenterContacts} and {@link com.carsharing.hosts.HostContacts} for names (synchronous
 * queries, one hop, each through Support's own port); listens to Payments' and Balances' events. It never changes
 * another module: money and account actions stay with their owners. Own schema {@code support}; publishes
 * {@code SupportCaseOpened}, {@code SupportReplyPosted} and {@code SupportCaseSolved}, which only Notifications
 * listens to. Built to become a separate app: everything it needs from others is a port or an event.
 */
@ApplicationModule(
        displayName = "Support",
        allowedDependencies = {"shared", "booking", "renters", "hosts", "payments :: events", "balances :: events"}
)
package com.carsharing.support;

import org.springframework.modulith.ApplicationModule;
