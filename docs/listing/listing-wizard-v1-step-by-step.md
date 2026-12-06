# Listing a car, v1: step by step (Turo style)

Iteration 1 of "List your car". Earlier, a host created a listing in one request (`POST /api/v1/listings`, status
`DRAFT`) and published it. This iteration replaces that with a resumable, step-by-step flow modelled on Turo's host
onboarding. Keep later iterations as new files (`listing-wizard-v2-...md`).

## 1. Turo's flow and ours

Turo asks, in this order: your car, profile photo, mobile number, driver's license, your goals, monthly trips, car
availability, vehicle details, car photos, payout, safety & quality standards, submit. Hosts who already host skip the
steps about themselves. Each step is one screen with a left-hand list of steps, progress, Back and "Save and continue".
Leaving the flow and coming back opens the first step not done yet.

| # | Step | Owner (bounded context) | Saved by | Required to publish |
|---|---|---|---|---|
| 1 | Your car (VIN or make/model/year, odometer, clean title, location, transmission) | Listing | `PUT /listings/{id}/car` | yes |
| 2 | Profile photo | Hosts | `PUT /hosts/me/profile-photo` | for activation |
| 3 | Mobile number (SMS code) | Hosts | `POST /hosts/me/phone-verification`, `PUT /hosts/me/phone-number` | for activation |
| 4 | Driver's license | Hosts | `PUT /hosts/me/driver-license` | for activation |
| 5 | Your goals | Listing | `PUT /listings/{id}/goals` | no (optional) |
| 6 | Monthly trips | Listing | `PUT /listings/{id}/monthly-trips` | no (optional) |
| 7 | Car availability and daily price | Listing | `PUT /listings/{id}/availability` | yes |
| 8 | Vehicle details (plate, body, fuel, seats, doors, features, description) | Listing | `PUT /listings/{id}/vehicle-details` | yes |
| 9 | Car photos | Listing (images in Media) | `PUT /listings/{id}/photos` | yes, at least 1 |
| 10 | Payout (placeholder: saved, no money moves) | Hosts | `PUT /hosts/me/payout-account` | for activation |
| 11 | Safety & quality standards (+ host agreement once) | Listing (+ Hosts) | `POST /listings/{id}/safety-standards-acknowledgement`, `POST /hosts/me/agreement-acceptance` | yes |
| 12 | Submit | Listing | `POST /hosts/me/activation` if still onboarding, then `POST /listings/{id}/publication` | |

## 2. Is it only the Listing module? (DDD check)

Mostly, but not only. Steps 2, 3, 4 and 10 describe the **host**, not the car: they are done once per host account
and reused for every car, so they belong to the Hosts context (`HostAccount`), as the payout account and agreement
already did. Putting them on the listing would duplicate them per car and mix two aggregates' invariants. Two other
contexts help without owning anything new: Media stores the images, Notifications sends the SMS code.

- **Listing** owns the `Listing` aggregate, its steps, its lifecycle and pausing.
- **Hosts** owns profile photo, phone number, driver's license, payout account, agreement and activation.
- **Booking** only reacts: a paused listing closes the car's calendar (`ListingPaused`), resuming reopens it (`CarListed`).
- **Vehicle catalog** (new, generic subdomain, stateless) answers "which makes, models and years exist" and decodes VINs.

The wizard is one screen for the host, but the frontend saves each step to the module that owns it.

## 3. Listing lifecycle

```
start ──> IN_PROGRESS ──publish──> ACTIVE <──resume── PAUSED
              │                      │  └────pause────────^
              │                      └──delist──> DELISTED ──publish (relist)──> ACTIVE
              └──publish while the host is not active yet──> SUBMITTED ──HostActivated──> ACTIVE
```

- `IN_PROGRESS` replaces `DRAFT` (migration V9 renames old rows). A listing can be started before the host account is
  active, so the car is the first step, like on Turo.
- `Listing.completedSteps` records the steps done; `nextStep()` is the first required step not done. The frontend
  resumes there; `?step=` opens any step.
- `publish(knownHost)` checks every required step (`ListingStep.REQUIRED_FOR_PUBLICATION`) and that all photos are
  processed. If Listing has not seen `HostActivated` yet, the listing becomes `SUBMITTED` and goes live when it arrives.
- `pause()` (ACTIVE → PAUSED) publishes `ListingPaused`; `resume(host)` (PAUSED → ACTIVE) publishes `CarListed`.
- Steps stay editable after publication; the rules of each step live in the aggregate (`describeCar`, `setAvailability`, ...).

## 4. Rules in the aggregates

- `Listing.describeCar`: the car is at most 20 years old (`MAX_CAR_AGE_YEARS`), has a clean title, odometer below 200,000 km.
- `Listing.arrangePhotos`: 1 to 20 photos, each once, only the host's own public images (checked against Listing's
  local `HostImage` copy filled from Media's `ImageProcessed`).
- `HostAccount.submitDriverLicense`: valid on the day, host at least 21.
- `HostAccount.confirmPhoneNumber`: only with an accepted code (checked through the port `hosts.HostPhoneVerifier`,
  implemented in Notifications on top of `IPhoneVerification`; this keeps Hosts free of a dependency on Notifications).
- `HostAccount.activate`: needs `missingForActivation()` to be empty (profile photo, phone, license, payout, agreement).

## 5. Images: permanent URLs in the entity

Decision (Marko): the listing and the host keep their images in their own entities. Media publishes `ImageProcessed`
with permanent CDN URLs for public images. Listing keeps `listing.host_images` and Hosts keeps `hosts.uploaded_images`
(local copies, by image id and uploader), and fill `Listing.photos` (JSONB `CarPhoto` list: id, spec version, four URLs)
and `HostAccount.profilePhoto`. A photo arranged before processing finished gets its URLs when the event arrives;
a re-processed image (higher spec version) replaces the URLs. Private images (driver's license scans, later) would be
kept by id only.

## 6. Vehicle catalog (make, model, year, VIN)

- **Years:** current year − 20 to current year + 1 (`ModelYears`).
- **Makes and models:** NHTSA vPIC (`GetModelsForMakeYear`, free, no key) merged with a curated CSV of EU models and
  their production years (`vehiclecatalog/models.csv`), since vPIC covers only cars sold in the US. Names are
  deduplicated ignoring case and accents; results are cached.
- **VIN:** vPIC `DecodeVinValues` prefills make, model, year and transmission; for European VINs that vPIC does not
  know, the WMI (first three characters, `wmi.csv`) still gives the make. The host can change everything afterwards.
- Endpoints: `GET /vehicle-catalog/model-years`, `/makes?year=`, `/models?make=&year=&query=`, `/vins/{vin}`.
- Alternatives considered for Europe (paid): DVLA (UK only, by plate), CarQuery, Auto-Data, JATO. Swapping is one adapter
  (`IVehicleDataSource`).

## 7. Frontend

`/host/vehicles` (My cars: status, continue setup, pause, resume), `/host/vehicles/new` (continue an unfinished car or
start a new one), `/host/vehicles/{id}/setup` (the wizard). Feature `listing` owns the wizard and the listing steps,
feature `hosts` the host steps, feature `media` the upload hook. Hosts who were already active when the wizard opened
do not see the host steps.

## 8. Not done in v1

- Real payouts (step 10 only stores the IBAN) and a real SMS provider (codes are logged; `PHONE_VERIFICATION_FIXED_CODE`
  for local scripts).
- Driver's license photo and identity verification by staff.
- Calendar blocking per date (availability is notice and trip length only).
