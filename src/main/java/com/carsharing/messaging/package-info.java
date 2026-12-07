/**
 * Messaging: the 1-on-1 chat between a renter and a host (docs/messaging/messaging-v1-plan.md).
 * <p>
 * One {@code Conversation} per renter and host, opened by Booking's events ({@code BookingRequested},
 * {@code BookingConfirmed}); each booking between them adds system notices and a trip reference (a local copy of the
 * car, dates and status). Participants send text messages, react to them and mark them read; presence and every
 * change are pushed to the other side over STOMP ({@code /ws}, authenticated by a ticket the logged-in account gets
 * from the REST API). Messages may carry photos: public Media images whose URLs Messaging copies from
 * {@code media :: events} (docs/messaging/messaging-v2-photos-and-live-new-chats.md).
 * <p>
 * Downstream of Booking (events only) and asks the open host services {@link com.carsharing.renters.RenterContacts}
 * and {@link com.carsharing.hosts.HostContacts} for display names when it opens a conversation (one hop, through
 * its own port {@code IParticipantDirectory}); keeps hosts' profile photos from Hosts' {@code HostPublicProfileChanged}. Own schema {@code messaging}; publishes {@code ConversationStarted}
 * and {@code MessageSent}. Nothing depends on it.
 */
@ApplicationModule(
        displayName = "Messaging",
        allowedDependencies = {"shared", "booking :: events", "renters", "hosts", "hosts :: events",
                "media :: events"}
)
package com.carsharing.messaging;

import org.springframework.modulith.ApplicationModule;
