# Kafka step 0 v1: mirror the cross-service events, extract nothing

Date: 8 December 2026. Status: built on branch `feature/kafka-step0`, merged into `main`.

Question asked: "Step 0 of the move to microservices: bring Kafka into the running modular monolith, with no service
extracted yet."

Built on: `microservices-grouping-v1-by-the-book.md` (the eight services), `microservices-grouping-v2-review-media-first.md`
(step 0, decisions D1 and D6) and the event flows sheet `docs/diagrams/18-event-flows-v6-by-the-book`.

## What step 0 is, and what it is not

The grouping v2 review puts a "step 0" before any extraction: events behind a broker with versioned contracts (D6),
and contact copies instead of synchronous contact lookups (D1). This iteration does **the broker half (D6)**:

- One Kafka node (KRaft mode, no ZooKeeper) and a web UI in `docker-compose`.
- `spring-modulith-events-kafka`: every event type marked `@Externalized` is mirrored to a Kafka topic.
- Topic names, keys, JSON body, headers and the rules for changing an event's shape.
- The app runs as before when Kafka is down.

It does **not**:

- extract a service, or change who calls whom;
- add a single Kafka consumer. Every listener in the monolith still runs in-process, exactly as before. Kafka is a
  mirror that later services will read from;
- do D1. The contact events (`RenterRegistered`, `RenterEmailChanged`, `HostRegistered`, `HostEmailChanged`,
  `HostPublicProfileChanged`, ...) are now on Kafka, which is what D1's copies need. Building the copies in
  Notifications, Messaging, Reviews, Claims and Support (and Support's `AgentContacts`) is its own piece of work.

## What the sources say

Checked online on 8 December 2026 unless marked otherwise.

- **Spring Modulith** externalizes an event type annotated `@Externalized`. The annotation value is the routing target:
  the topic, then `::`, then the key; the key may be a SpEL expression evaluated on the event, such as
  `#{customerId()}`, which selects the partition. The externalizer is a listener of the event publication registry,
  so the registry is the outbox: the entry is stored with the business transaction and completed when the broker
  accepted the message.
  [spring.io blog, 2023](https://spring.io/blog/2023/09/22/simplified-event-externalization-with-spring-modulith),
  [reference 1.1](https://docs.spring.io/spring-modulith/reference/1.1/events.html),
  [Baeldung](https://www.baeldung.com/spring-modulith-event-externalization).
  The 2.2 source (`KafkaEventExternalizerConfiguration`, `EventExternalizerModuleListener`, read in the jar) confirms
  it: the Kafka externalizer is an `@ApplicationModuleListener` (async, after commit), and it serializes with the
  application's Jackson 3 `JsonMapper` through `ByteArrayJacksonJsonMessageConverter`.
- **Kleppmann**, *Should you put several event types in the same Kafka topic?* (2018): Kafka keeps order only within a
  partition, so events that must stay in order belong in one topic with the same key. His rule of thumb: all events
  of one aggregate in one topic.
  [martin.kleppmann.com](https://martin.kleppmann.com/2018/01/18/event-types-in-kafka-topic.html)
- **Richardson**, *Transactional outbox* (microservices.io, from memory, not re-checked): a service must update its
  database and publish a message atomically; storing the message in the same transaction and relaying it later is
  the outbox. Modulith's registry is exactly that.
- **Fowler**, *TolerantReader* (from memory, not re-checked): a consumer reads only the fields it needs and ignores the
  rest, so the producer can add fields without breaking it. That is the rule for changing an event below.
- **Newman** (quoted in grouping v2): without agreed contracts, every event change becomes a lockstep deployment, the
  distributed monolith D6 is meant to prevent.

## Decisions

### 1. Which events go to Kafka

**Rule: an event is externalized when a module in another of the eight future services listens to it.** Events that
only modules of the same future service listen to stay in-process, and so do events nobody listens to. A Kafka topic
is a public contract; the fewer events are public, the fewer contracts there are to keep.

The future services (grouping v1): Trips (Booking, Payments, Inspections, Claims), Notifications, Media, Community
(Messaging, Reviews), Support, Host payouts (Balances), Catalog (Listing, Favourites), Accounts (Renters, Hosts).
I listed every listener of every event in the code (`grep` of each event name outside its own module) and applied the
rule. 77 of the app's event types pass it:

| Topic | Key | Events | Read later by |
|---|---|---|---|
| `carsharing.renters.renter-accounts` | `renterId` | `RenterRegistered`, `RenterEmailChanged`, `RenterPasswordChanged`, `DriverLicenseVerified`, `LicenseCheckNeedsRetry`, `RenterSuspended`, `RenterTerminated`, `RenterReinstated`, `RenterClosed` | Notifications, Trips (Booking), Support |
| `carsharing.renters.email-change-requests` | `renterId` | `RenterEmailChangeRequested` | Notifications |
| `carsharing.hosts.host-accounts` | `hostId` | `HostRegistered`, `HostEmailChanged`, `HostPasswordChanged`, `HostActivated`, `HostPublicProfileChanged`, `HostSuspended`, `HostTerminated`, `HostReinstated`, `HostClosed` | Notifications, Catalog, Trips, Community, Support, Host payouts |
| `carsharing.hosts.email-change-requests` | `hostId` | `HostEmailChangeRequested` | Notifications |
| `carsharing.listing.listings` | `listingId` | `CarListed`, `ListingPriceChanged`, `ListingBookingTermsChanged`, `ListingSummaryChanged`, `ListingDeliveryChanged`, `ListingSecurityDepositChanged`, `ListingPaused`, `ListingDelisted`, `ListingRemoved`, `ListingRestored` | Trips (Booking), Notifications |
| `carsharing.booking.bookings` | `bookingId` | `BookingRequested`, `BookingConfirmed`, `BookingDeclined`, `BookingRequestExpired`, `BookingCancelled`, `TripStarted`, `BookingCompleted`, `TripEndedEarly`, `EarlyReturnRequested`, `EarlyReturnAccepted`, `EarlyReturnDeclined`, `EarlyReturnWithdrawn`, `EarlyReturnMissed`, `PickUpReminderIssued`, `ReturnReminderIssued` | Notifications, Community, Host payouts |
| `carsharing.claims.damage-claims` | `claimId` | `DamageClaimFiled`, `DamageClaimAnswered`, `DamageClaimDecided`, `DamageClaimWithdrawn` | Notifications, Support |
| `carsharing.payments.trip-payments` | `tripPaymentId` | `TripPaymentCaptured`, `TripPaymentRefunded`, `TripPaymentRefundFailed`, `TripPaymentDisputed`, `TripPaymentDisputeClosed` | Host payouts, Support |
| `carsharing.payments.claim-charges` | `claimId` | `ClaimChargeReminderIssued`, `ClaimChargeOverdue`, `ClaimAutoChargeFailed`, `ClaimChargeEscalated`, `ClaimChargePaid`, `ClaimChargeCoveredByPlatform` | Notifications, Support, Host payouts |
| `carsharing.payments.security-deposits` | `bookingId` | `SecurityDepositHeld`, `SecurityDepositRenewalFailed`, `SecurityDepositReleased`, `SecurityDepositKeptForClaim`, `SecurityDepositCaptured`, `SecurityDepositApplied`, `SecurityDepositRefunded` | Notifications, Support, Host payouts |
| `carsharing.balances.payouts` | `payoutId` | `PayoutFailed` | Support |
| `carsharing.media.images` | `imageId` | `ImageProcessed`, `ImageRejected` | Accounts, Catalog, Trips, Community, Support |
| `carsharing.reviews.trip-reviews` | `bookingId` | `CarReviewSubmitted`, `RenterReviewSubmitted`, `TripReviewsPublished` | Notifications |
| `carsharing.support.cases` | `caseId` | `SupportCaseOpened`, `SupportReplyPosted`, `SupportCaseSolved`, `SupportReplyOverdue` | Notifications |

Not externalized, and why:

- listened to only inside the same future service: `DatesBlocked` (Booking's own) and `PaymentMethodRemoved`
  (Payments' own);
- listened to by nobody: `DatesUnblocked`, `TripPaymentAuthorized`, `TripPaymentVoided`, `TripPaymentFailed`,
  `PaymentMethodAdded`, `SecurityDepositLapsed`, `HostEarningRecorded`, `HostEarningAvailable`, `PayoutSent`,
  `PayoutAccountReady`, `PayoutAccountRestricted`, `CarDamageReported`, `CarDamageRepaired`,
  `TripInspectionCompleted`, `CarFavourited`, `CarUnfavourited`, `ConversationStarted`, `MessageSent`,
  `CarReviewRemoved`, `RenterReviewRemoved`; and the internal events in `domain.event` packages.

The day a module in another service starts listening to one of these, the event gets the annotation in the same
change (now a rule in `CONVENTIONS.md` section 9).

Inside Trips, Booking ⇄ Payments, Booking → Inspections and Claims → Payments stay in-process after the split too
(grouping v2: they are one service). Their events are on Kafka only because other services also follow them.

### 2. Topic names: one topic per aggregate, `carsharing.<module>.<aggregate-plural>`

- **Per aggregate, not per event type.** Kleppmann's rule: events of one aggregate must stay in order for a reader
  that keeps a copy (a booking is requested, confirmed, started, completed), and Kafka orders only inside a partition
  of one topic. A topic per event type would let `BookingCompleted` overtake `BookingConfirmed`. A topic per module
  would mix unrelated streams with different volumes (Payments has three aggregates).
- **`carsharing.`** names the system, so the topics can share a cluster with other systems.
- **`<module>`** is the bounded context that owns the topic. When a module moves to its own service, its topics move
  with it and keep their names.
- **`<aggregate-plural>`**, in kebab-case like the REST paths: `bookings`, `renter-accounts`, `trip-payments`.
- **No version in the name.** A new topic is made only for a breaking change of the key or of the whole stream
  (section 4), and only then does it get a suffix (`...bookings-v2`).
- **One exception, for data, not for structure.** `RenterEmailChangeRequested` and `HostEmailChangeRequested` carry the
  raw email change token (the account stores only its hash). They get their own topics,
  `carsharing.renters|hosts.email-change-requests`, with a 1 day retention (the link expires after 24 hours). Later
  they can get an ACL that lets only Notifications read them. Their order against the other account events does not
  matter.

The topic is written only in the event's annotation. `shared.infrastructure.messaging.ExternalizedEventTypes` scans the
annotations at startup and creates the topics (`KafkaAdmin.NewTopics`): 3 partitions and replication factor 1 locally
(`app.event-topics.*`; 3 replicas in production). The broker's auto-creation is off, so a typo in an annotation cannot
quietly create a second topic.

### 3. Key: the aggregate's id

`@Externalized("carsharing.booking.bookings::#{bookingId()}")`: the key is the id of the aggregate that published the
event, as a UUID string. Same aggregate, same partition, so a reader sees its events in the order they were sent.
For aggregates whose id is another aggregate's id (`SecurityDeposit` and `TripReview` use the booking id, `ClaimCharge`
uses the claim id), the key is that id.

The key is not a renter or host id on booking topics: a renter's bookings are independent of each other, and keying
by aggregate spreads the load evenly.

### 4. The message: JSON body, three headers, and how its shape may change

**Body:** the event record as JSON, written by the application's own Jackson 3 mapper. Dates are ISO strings
(`"2027-04-05"`, `"2026-12-08T22:56:35.042649Z"`), ids are UUID strings, `Money` is `{"amount": 84.00,
"currency": "EUR"}`. The Kafka mapper gets one mix-in, so `Money.isPositive()` no longer leaks in as `"positive": true`
(the event publication registry's own JSON still has it; that one is internal). JSON and not Avro or Protobuf: every
consumer for the foreseeable future is a Spring service of this project, the registry already stores the same JSON, and
a schema registry would be one more server to run for one developer. Revisit when a consumer is not ours.

**Headers:**

| Header | Value | Why |
|---|---|---|
| `event-type` | the record's simple name, `BookingConfirmed` | a topic holds several event types; a reader picks the type without parsing the body. Framework-neutral. |
| `event-id` | the event's `eventId` | the same in every delivery, so a reader can drop duplicates (delivery is at least once). |
| `__TypeId__` | the same simple name | Spring Kafka's type header, for Spring consumers (`spring.json.type.mapping=BookingConfirmed:...`). Set to the logical name, never the Java class, so no package name leaks into the contract. |

The record's simple name is therefore part of the contract, and it must be unique across modules (the scan refuses
to start otherwise).

**How an event's shape may change (D6).** Each event record in an `events` package is now published language:

1. **Allowed at any time:** add a field. Consumers ignore fields they do not know (tolerant reader; Spring Boot's Jackson
   mapper turns `FAIL_ON_UNKNOWN_PROPERTIES` off, and other readers must do the same). A new field must be optional for readers: an old
   event on the topic does not have it.
2. **Never:** rename or remove a field, change its type or its meaning, or rename the record.
3. **A breaking change is a new event type.** Publish `BookingConfirmedV2` next to `BookingConfirmed` on the same
   topic and key, move the consumers, then stop publishing the old one. Two event types are cheaper than two topics
   because the order of the aggregate's events is kept.
4. **A new key or partitioning is a new topic** (`...-v2`), filled in parallel until consumers have moved.
5. The topic, the key, the header names and the record name are the contract as much as the fields are.

### 5. The outbox, and Kafka being down

The Kafka externalizer is one more listener of the event publication registry (`public.event_publication`, the outbox
since the beginning):

- When an aggregate is saved, the registry stores one entry per listener in the same transaction, now including one
  for the Kafka externalizer (`EventExternalizerModuleListener.externalize`).
- After the commit, every listener runs asynchronously, in its own thread. The in-process listeners do not wait for
  Kafka, and Kafka does not wait for them.
- An entry is completed when Kafka acknowledged the record (`acks=all`, idempotent producer).

**When Kafka is down** (tested, below):

- **Startup:** creating the topics fails after the admin timeout (5 s), the error is logged and the app starts
  (`spring.kafka.admin.fail-fast=false`).
- **Sending:** a send waits at most `max.block.ms` (2 s) for the broker, then fails. The entry stays incomplete
  (status `FAILED`). The short timeout keeps the shared async executor free for in-process listeners.
- **Recovery:** Spring Modulith resends incomplete entries only on restart (`republish-outstanding-events-on-restart`).
  `shared.infrastructure.messaging.ExternalizationResendJob` runs every minute. It creates the topics if they are
  still missing, then resends the Kafka externalizer's entries that are at least a minute old (`app.event-topics.resend-*`).
  It touches no other listener's entries: retrying failed in-process listeners is still open item P1 of architecture
  review v2.
- **Switching it off:** `EVENTS_EXTERNALIZATION_ENABLED=false` (`spring.modulith.events.externalization.enabled`)
  removes the externalizer, the topics and the job.

**Order is not guaranteed.** Two events of one booking get two outbox entries that are sent from two threads, and a
resend sends entries in no particular order. I saw it in the test: after a resend, `DriverLicenseVerified` came before
`RenterRegistered` on `carsharing.renters.renter-accounts`. The key keeps one aggregate in one partition, but the outbox
does not send in commit order. The in-process listeners have the same property today (they are async too), so
consumers follow the rules the local copies already follow: idempotent by `event-id`, forward-only states, and
"later `occurredAt` wins" (Inspections' `Trip`, Listing's `HostProfile`, Balances' `PayoutHost`). Spring Modulith's
`serialize-externalization` would send one event at a time. I left it off: while Kafka is down, every async thread
would wait behind one blocked send, and in-process listeners share those threads.

### 6. Local infrastructure

- `apache/kafka:4.4.0`, one node as broker and controller (KRaft), `localhost:9092` from the Mac, `kafka:19092` from
  containers, auto-creation off, data in the `kafka-data` volume.
- `kafbat/kafka-ui:v1.5.1` (the maintained fork of provectus kafka-ui) on http://localhost:8085: topics, records with
  their keys and headers.
- The API is only a producer (`spring.kafka.producer`: `acks=all`, idempotence, `max.block.ms` 2 s,
  `delivery.timeout.ms` 30 s, reconnect backoff up to 30 s so a stopped broker does not flood the log).

## Verification (8 December 2026)

- `./mvnw -DskipTests compile`: passes.
- Spring Modulith `ApplicationModules.of(CarSharingApplication.class).detectViolations()`, from a throwaway class
  against the compiled branch (no test added): **16 modules, 0 violations**.
- Test instance of the branch on `:8081` against its own database (`carsharing_kafka_test`), so the running `:8080`
  and its data stayed untouched:
  1. **Kafka stopped.** The app started in 12.3 s (about 5 s of it waiting for the admin client; 8 s with Kafka up).
     `scripts/seed-demo.sh` (host, photos, six cars, renter) and a booking flow (card, hold, instant booking, renter
     cancels) both worked. Registry: 175 in-process entries `COMPLETED`, 32 Kafka entries `FAILED`.
  2. **Kafka started.** Within about 1.5 minutes the resend job created the 14 topics and sent all 32 entries
     (`COMPLETED`, the second attempt for each).
  3. **Kafka up, live booking flow.** `BookingConfirmed` and `BookingCancelled` on `carsharing.booking.bookings` with
     key = the booking id, `TripPaymentCaptured` and `TripPaymentRefunded` on `carsharing.payments.trip-payments` with
     key = the trip payment id, all within a second, headers `event-type`, `event-id` and `__TypeId__: BookingConfirmed`.
     `email-change-requests` topics have `retention.ms=86400000`.

## Open after this step

- **D1, contact copies** in Notifications, Messaging, Reviews, Claims and Support, filled from the account topics, and
  Support's `AgentContacts` as events. That is the other half of step 0.
- **The first consumer.** With Media first (grouping v2), the monolith's six listeners of `ImageProcessed` and
  `ImageRejected` become Kafka consumers once Media runs on its own. They need idempotency by `event-id` and a
  dead-letter topic.
- **Production settings:** 3 brokers, replication factor 3, `min.insync.replicas` 2, TLS and SASL, ACLs (only
  Notifications reads the email change topics), retention per topic.
- **Retrying failed in-process listeners** (architecture review v2, P1) could reuse `ExternalizationResendJob` with a
  wider filter.
- A health indicator for Kafka (Boot has none), if the outbox backlog should show on `/actuator/health`.
