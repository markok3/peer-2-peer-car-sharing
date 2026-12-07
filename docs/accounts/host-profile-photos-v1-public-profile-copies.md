# Host profile photos everywhere (v1: public profile copies)

Marko asked for the host's profile photo to show everywhere it is available: messages, the menu bar and the car page.
Hosts upload a profile photo while onboarding (Media image, `HostAccount.profilePhoto`), but until now only the host
saw it, in their own settings.

## What renters and hosts see

| Screen | What shows | Data |
|---|---|---|
| Car page, "Hosted by" | host's photo and first name | `GET /api/v1/listings/{id}` → `host { firstName, photoUrl }` |
| Renter's trips list and trip page | host's photo and first name | `BookingResponse.hostFirstName`, `hostPhotoUrl` |
| Inbox list, chat header, chat bubbles | counterpart's photo | `ParticipantResponse.photoUrl` |
| Host portal sidebar account button, site header menu button | the logged-in host's own photo | `HostAccountResponse.profilePhoto` (frontend session) |
| Everywhere without a photo (renters, hosts without one) | initials | shadcn `Avatar` fallback |

Favourites cards show cars only, so they get no host photo.

## Design

Split-readiness rules apply: no module reads another module's tables, state travels by events, a module answers from
its own data.

1. **Hosts publishes** `HostPublicProfileChanged(eventId, occurredAt, hostId, firstName, photoThumbnailUrl)`:
   on opening the account, on a first-name change (in the app or copied from Keycloak at login), on a new profile
   photo and when Media reprocesses it. It is the host's *public* profile: first name and the 320 px thumbnail URL
   of a public image. Nothing private (last name, email, phone, payout data) is in it.
2. **Each module that shows a host keeps its own copy**, filled only from that event and keyed by host id:
   - Listing `HostProfile` (`listing.host_profiles`). Not on `Host`: Listing's `Host` means "may list" and exists only
     after `HostActivated`, while a host shares a profile during onboarding.
   - Booking `TripHost` (`booking.trip_hosts`). Booking's first dependency on Hosts, events only.
   - Messaging `ParticipantPhoto` (`messaging.participant_photos`), one row per account (role kept for renters later),
     instead of a photo column on each conversation, so a new photo needs one row update.
   Each copy keeps `changedAt` = the event's `occurredAt` and ignores older or repeated events (events can be
   redelivered and arrive out of order).
3. **Responses look the copy up** when they are built; no listing, booking or conversation stores the photo.
4. **Backfill:** `hosts.host_accounts.public_profile_shared_at` is set whenever the event is registered.
   `PublicProfileBackfillJob` (on `ApplicationReadyEvent`) publishes the event once for accounts where it is NULL
   (accounts opened before this change); afterwards it finds nothing.

Rejected: asking `HostContacts` synchronously while serving the car page (a public, hot read path would depend on
Hosts being up), and copying the photo onto each listing or conversation (every photo change would touch many
aggregates, against "never copy host data onto a listing").

## Migrations

V70 hosts (`public_profile_shared_at`), V71 listing (`host_profiles`), V72 messaging (`participant_photos`),
V73 booking (`trip_hosts`). Host profile photo migrations use V70–V79.

## Frontend

`../peer-2-peer-car-sharing-frontend`: the logged-in host's photo goes into the session cookie at login (from
`PUT /hosts/me`) and when the host changes it, so the header and sidebar need no extra API call per page. Car page,
trips and messaging use the fields above with `Avatar` + `AvatarImage` + `AvatarFallback` (initials).
