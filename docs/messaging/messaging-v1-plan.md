# Messaging v1: renter and host chat (plan and scenarios)

Status: v1, built on `feature/messaging` (backend and frontend). Keep later iterations as new `-v2-...` files.

## 1. What we are building

A 1-on-1 chat between a renter and a host, opened by Booking, so the two sides can sort out the trip
(pick-up spot, keys, questions) without leaving the app. Reference: Marko's allchat (`all-chat-monolith`,
`all-chat-frontend-monolith`). We reuse its frontend ideas (STOMP client, cursor history, keeping the scroll
position when older messages load, jump-to-bottom button) but redesign the backend as a DDD bounded context.

In scope: conversations created from booking events, system notices for the booking's life, text messages,
reactions, read receipts, online presence, cursor-paginated history with infinite scroll up and a scroll-to-bottom
button, real-time updates over WebSocket (STOMP) secured by the Keycloak login.

Not in v1: attachments, editing or removing messages, typing indicators, email or push notifications about new
messages, staff access, blocking or reporting.

## 2. Ubiquitous language

| Term | Meaning |
|---|---|
| Conversation | The one chat between one renter and one host. At most one per pair; every booking between them adds to it. |
| Participant | The renter or the host of a conversation (`ParticipantRole` RENTER or HOST). Staff are never participants. |
| Message | Something said in a conversation: a participant's text, or a system notice. Numbered by `sequence` (1, 2, 3...) inside its conversation. |
| System notice | A message from the platform about a booking ("Your trip is confirmed. You can message Ana about anything..."). Each side gets its own wording. Cannot be reacted to. |
| Trip reference | Messaging's own copy of a booking between the two (car, dates, status), filled from Booking's events, so the chat header can show the trip. |
| Read marker | The highest `sequence` a participant has seen. Moves forward only. |
| Reaction | One emoji a participant puts on another's or their own message. One per participant per message; picking another replaces it. |
| Presence | Whether a participant has the app open (a live WebSocket session) and when they were last seen. Not stored. |

## 3. Design (backend module `messaging`)

**Why one conversation per renter-host pair, not per booking:** the request was "only 1 on 1". The same renter
booking the same host twice keeps one history, and each booking shows up as system notices and a trip reference.

**Aggregates (own schema `messaging`):**

- `Conversation` (`messaging.conversations`): the pair (`renter`, `host` participants with display name and read
  marker), `lastSequence`, a summary of the last message for the inbox, and `trips` (JSONB trip references).
  Rules: `start`, `post` (only a participant, text 1-2000 characters, the sender's read marker moves to their own
  message), `postNotice` (system), `markRead` (forward only, never past `lastSequence`), `recordTrip`,
  `unreadFor(role)` (= `lastSequence - readMarker`), `ensureParticipant`.
- `Message` (`messaging.messages`): conversation id, sequence, sender role (RENTER, HOST, SYSTEM), text or the
  notice (kind + text for the renter + text for the host), booking id of a notice, `sourceEventId` (a redelivered
  booking event never posts the same notice twice), reactions (JSONB). Rules: `react` (system notices take no
  reactions; one per participant, replaces), `removeReaction`.

**One aggregate per transaction, documented exception:** posting saves the `Conversation` (next sequence, last
message, sender's read marker) and the new `Message` together, the same pattern as `BookingServiceImpl.book`: the
conversation hands out the sequence and the message is created from it. The conversation row is locked
(`SELECT ... FOR UPDATE`) while posting, so two people writing at once get consecutive numbers instead of a 409.

**Events.** Published (`messaging.events`): `ConversationStarted`, `MessageSent` (both participants' ids, for a
future email or push notification). Internal (`messaging.domain.event`): `ConversationRead`, `MessageReactionChanged`.
Messaging's own listener turns all four into real-time pushes after commit.

**Booking -> Messaging (events only):**

| Booking event | Messaging does |
|---|---|
| `BookingRequested` | open the conversation if new; notice "request sent" (renter) / "Bo wants to book your car, reply before..." (host) |
| `BookingConfirmed` | open the conversation if new; notice "Your trip is confirmed. You can message <host> about anything: pick-up, keys, questions." / "<renter> booked your <car>. Say hi and share pick-up details." |
| `BookingDeclined`, `BookingRequestExpired`, `BookingCancelled`, `TripStarted`, `BookingCompleted` | notice on the pair's conversation, trip reference status updated |

**Names:** when it opens a conversation Messaging asks `renters.RenterContacts` and `hosts.HostContacts` (open
host services, one hop) through its own port `IParticipantDirectory` and keeps "Ana P." as a local copy.

**Read receipts:** each participant's read marker. My message shows one tick when sent and two pink ticks once the
other side's marker reaches it. The frontend moves my marker when the newest message is on screen and the tab is
visible.

**Presence:** an in-memory `PresenceTracker` counts each account's live STOMP sessions (several tabs count as one
person; offline when the last one closes) and keeps "last seen". Going online or offline is pushed to the
counterparts of that account's conversations. Single instance only; a Redis-backed tracker replaces it behind the
same port when the app scales out.

**Real time: STOMP over a plain WebSocket at `/ws`, secured by the Keycloak login through a ticket.** The frontend
keeps tokens on the server (httpOnly session cookie), so the browser cannot put an access token into the STOMP
CONNECT frame. Instead: a server action calls `POST /api/v1/messaging/realtime-tickets` with the access token, gets a
random single-use ticket valid for 30 seconds, and the browser sends it in the CONNECT frame (`ticket` header).
The channel interceptor redeems it and sets the principal (`renter:<id>` / `host:<id>`, the same name auditing uses).
After CONNECT the client may only SUBSCRIBE to `/user/queue/messaging`; any SEND is refused. Every command goes
through REST (validated, audited, same security rules); the socket only pushes. Envelope:
`{ type, conversationId, payload }` with types `MESSAGE_SENT`, `REACTION_CHANGED`, `CONVERSATION_READ`,
`PRESENCE_CHANGED`, `CONVERSATION_STARTED`. STOMP heartbeats every 10 s; the client reconnects with a new ticket
and reloads what it shows.

**REST (`RENTER` or `HOST`):**

| Method and path | What |
|---|---|
| `GET /api/v1/conversations` | my inbox, newest activity first (counterpart, presence, last message, unread count, latest trip) |
| `GET /api/v1/conversations/{id}` | one conversation with both read markers and its trips |
| `GET /api/v1/conversations/with/{counterpartId}` | my conversation with that host (renter) or renter (host); from the trip page |
| `GET /api/v1/conversations/{id}/messages?before={sequence}&limit=30` | history, oldest to newest; `before` empty = latest page; `hasMore` + `oldestSequence` is the next cursor |
| `POST /api/v1/conversations/{id}/messages` | send `{ text }` |
| `PUT /api/v1/conversations/{id}/messages/{messageId}/reaction` | react `{ emoji }` (replaces mine) |
| `DELETE /api/v1/conversations/{id}/messages/{messageId}/reaction` | remove my reaction |
| `PUT /api/v1/conversations/{id}/read-marker` | `{ upToSequence }` |
| `POST /api/v1/messaging/realtime-tickets` | a ticket for the WebSocket CONNECT |

Reactions offered: 👍 ❤️ 😂 😮 😢 🙏 (`Reaction.ALLOWED`).

## 4. Frontend (feature `messaging`)

- Routes: renter `/inbox` and `/inbox/[conversationId]` (`/inbox?with=<hostId>` from the trip page), host
  `/host/messages` and `/host/messages/[conversationId]` (`?with=<renterId>`). Two panes on desktop (list + chat),
  one on mobile. "Messages" in the host sidebar and the renter account menu; "Message host / renter" on the trip page.
- Layers as in CONVENTIONS.md: components -> hooks -> thunks -> `"use server"` api (`messagingApi.ts`); the STOMP client
  (`@stomp/stompjs`, `realtimeClient.ts`) is a service used by `useRealtimeMessaging`, which dispatches pushes into the
  `messaging` slice.
- Store: conversations by id, messages per conversation (sorted by sequence, deduplicated by id), paging cursor,
  presence by participant, optimistic sends (a temporary message until the server answers or the push arrives).
- From allchat: older messages load when the top sentinel scrolls into view, and the scroll position is kept by
  pinning the first visible message (measure before, shift `scrollTop` by the difference after, `overflow-anchor: none`);
  the list follows new messages only when the bottom was already on screen; otherwise a round "scroll to bottom"
  button appears with the count of new messages.
- shadcn only: `ScrollArea`, `Avatar`, `Badge`, `Button`, `Popover`, `Tooltip`, `Textarea` in a `Field` (React Hook
  Form + zod), `Skeleton`, `Empty`, `Item`. Midnight Pink: my bubbles `bg-primary text-primary-foreground` (sky blue
  under `.mode-host`), theirs `bg-muted`, notices as centred `bg-accent-soft`-style cards, read ticks in primary.

## 5. Scenarios (BDD)

**Feature: a conversation opens with a booking**

- Given renter Ana and host Bo have never talked, when Ana books Bo's car instantly, then there is one conversation
  between Ana and Bo, and its first message is a system notice: Ana reads "Your trip is confirmed. You can message Bo
  about anything...", Bo reads "Ana booked your Golf. Say hi...".
- Given Ana sent a booking request, when Bo accepts it, then the same conversation gets a second notice (confirmed)
  and no second conversation is created.
- Given Ana and Bo already have a conversation from an earlier trip, when Ana books again, then the notice lands in
  that conversation and its header shows the new trip.
- Given the `BookingConfirmed` event is delivered twice, then the notice appears once.

**Feature: chatting**

- Given an open conversation, when Ana sends "Where do I pick up the keys?", then Bo sees it at once without
  reloading, his inbox moves the conversation to the top with an unread count of 1.
- Given Bo is not part of Ana's conversation with Cy, when Bo tries to read or post in it, then he gets 403.
- Given an empty or 2001-character text, then it is refused (422 / form error), nothing is sent.

**Feature: history**

- Given 95 messages, when Ana opens the chat, then she sees the latest 30 at the bottom; when she scrolls to the top
  the previous 30 load above without the view jumping; after three loads there is nothing more to load.
- Given Ana scrolled up, when Bo writes, then the view does not move and a "scroll to bottom" button shows "1 new";
  pressing it scrolls to the newest message. Given Ana is at the bottom, then a new message scrolls into view.

**Feature: read receipts**

- Given Ana sent a message Bo has not seen, then Ana sees one tick; when Bo opens the chat with the message on
  screen, then Ana's tick turns into two pink ticks without reloading, and Bo's unread count goes to 0.
- A read marker never moves backwards and never past the last message.

**Feature: reactions**

- Given Bo's message, when Ana reacts with ❤️, both see ❤️ under it; when Ana picks 👍, it replaces ❤️; when Ana
  removes it, it disappears for both.
- System notices cannot be reacted to (422).

**Feature: presence**

- Given Bo has the app open in two tabs, when he closes one, Ana still sees him online; when he closes the other,
  Ana sees "Last seen just now" within a few seconds.

**Feature: real-time security**

- A WebSocket CONNECT without a ticket, with an expired ticket or with a ticket already used is refused.
- After CONNECT, subscribing to anything other than `/user/queue/messaging`, or sending any frame, is refused.
- A host only ever receives pushes about the host's own conversations.

## 6. Build order

1. Backend: migration `V50__messaging_conversations.sql` (V40-V49 are kept for Payments, V42 is the damage register), aggregates,
   repositories, services, controllers, booking listener, WebSocket + ticket, presence, security rules, CONVENTIONS.md.
2. Frontend: models, api, slice/thunks/selectors, realtime client, hooks, components, routes, nav links, CONVENTIONS.md.
3. Check: `./mvnw compile`, frontend lint, type check and build; run against the local stack (two browsers: a renter
   and a host).
