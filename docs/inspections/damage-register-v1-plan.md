# Car damage register, v1: plan

Builds on the trip inspection (`trip-inspection-v2-scenarios-eight-photos.md`). Today a renter's damage report lives
only inside one inspection. From now on every damage a renter reports is **kept on the car**: the next renter sees the
car's known damage in their own damage step, ticks what is still there and only adds what is new. The host marks a
damage as repaired; it is never deleted.

## 1. Who owns it: Trip inspections

The register is part of the **Trip inspections** context (module `inspections`), not Listing.

- It speaks the inspection's language (damage, photos, reported at check-in or check-out, seen again) and is filled
  only from completed inspections.
- Listing cannot own it without a module cycle: Listing would have to listen to Inspections, which depends on
  Booking, which depends on Listing.
- New aggregate `CarDamage`, table `inspections.car_damages` (with `_aud`), keyed by its own id, referring to the car
  by `listing_id` and to the host by `host_id` (ids only, no foreign keys). Split-ready: it leaves with the module.

## 2. Ubiquitous language

| Term | Meaning |
|---|---|
| Known damage | An active `CarDamage` of a car: reported by a renter in an inspection and not repaired |
| Still there | A renter, in their damage step, confirms a known damage is still on the car (`seenAgain`) |
| New damage | Damage the renter adds in their damage step: 1 to 8 photos and an optional short note |
| Repaired | The host says a damage was fixed: the damage stays in the register with `REPAIRED`, `repairedAt` and an optional note, and is no longer shown as known damage |

## 3. Rules (in the aggregates)

- `TripInspection.reportDamage(actor, found, stillThere, newDamages, knownDamage, knownImages)`:
  - "No damage": nothing ticked, nothing new.
  - "Damage": at least one known damage ticked or one new damage; ticked ones must be active damage of **this car**;
    each new damage has 1 to 8 of the renter's own photos and a note of at most 500 characters; at most 8 new damages.
- `CarDamage.reported(...)`: created once per new damage when the inspection completes (its id is chosen in the
  inspection, so a redelivered event creates nothing twice).
- `CarDamage.seenAgain(inspectionId, at)`: counts a confirmation once per inspection; ignored once repaired.
- `CarDamage.markRepaired(host, note, now)`: only the car's host (ownership is the rule here), only while active.
  Soft: the row stays, status `REPAIRED`; Envers keeps every version (`car_damages_aud`).

## 4. Flow and events

1. The renter opens the damage step: the wizard shows the car's known damage (`GET /api/v1/car-damages?listingId=`).
2. The renter ticks "still there" and/or adds new damage, saved on the inspection (`PUT .../damage`).
3. The renter completes the inspection: `TripInspectionCompleted` (now also with `listingId`, `newDamageCount`,
   `confirmedDamageCount`).
4. Inspections' own listener `DamageRegisterListener` hears it and, **one damage per transaction**
   (`REQUIRES_NEW`, like Booking's request declines), creates the new `CarDamage`s and records "seen again" on the
   ticked ones. Idempotent.
5. Media's `ImageProcessed` also fills in the photos of `CarDamage`s (as it does for inspections).

To know the car, the inspection asks Booking's open host service `booking.Trips`, which now also returns `listingId`
(additive change of its published language). `TripInspection` keeps `listing_id`.

## 5. Photos and sizes

Unchanged Media pipeline: renters upload public images, Media keeps a cleaned master of at most 3200 px and makes
thumbnail 320, small 640, medium 1280 and large 1920 px WebP variants (never enlarged). The register shows the
thumbnail and opens the large one. New: the wizard **scales photos down in the browser** before uploading (longest
edge at most 2560 px, JPEG), so 12-48 MP phone photos upload fast on mobile data; smaller photos are sent as they are.

## 6. API

| Method and path | Who | What |
|---|---|---|
| `GET /api/v1/car-damages?listingId=` | anyone | The car's known (active) damage: notes, photos, reported when, last seen |
| `GET /api/v1/car-damages/history?listingId=` | the car's host | Everything, repaired included |
| `POST /api/v1/car-damages/{id}/repair` | the car's host | Mark repaired, optional note |
| `PUT /api/v1/trip-inspections/{bookingId}/{stage}/damage` | the renter | `{ damageFound, stillThereIds, newDamages: [{ description, imageIds }] }` (replaces v1's single note and photo list) |

`TripInspectionResponse` gains `listingId`, `stillThereIds` and `newDamages`.

## 7. Database (Flyway `V42__inspections_damage_register.sql`)

- `inspections.car_damages` and `car_damages_aud`.
- `inspections.trip_inspections`: `listing_id`, `still_there_damage_ids` (JSONB), `new_damages` (JSONB); the v1 column
  `damage_description` is no longer mapped (kept, commented, so old rows are not lost).

## 8. Frontend

- **Damage step:** "Did you find any damage?" No / Yes. Yes shows the car's known damage as cards with a "Still
  there" checkbox, then "New damage" cards (photos and a note) with "Add damage". RHF + zod, `useFieldArray`.
- **Car page (renters):** a "Known damage" section with photos, so renters know before they book.
- **Host portal:** `/host/vehicles/[carId]/damage`, linked from the host's cars: active and repaired damage, "Mark as
  repaired" (dialog with an optional note).
- Review step and the trip's "Car condition" card show ticked and new damage.

## 9. Not in v1

Damage claims and charging the renter, the host adding damage himself, notifying the host by email, reopening a
repaired damage.
