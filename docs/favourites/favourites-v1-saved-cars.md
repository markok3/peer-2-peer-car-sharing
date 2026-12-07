# Favourites v1: renters save cars with the heart

Status: built (backend module `favourites`, frontend feature `favourites`). Later iterations go into new
`favourites-v2-...` files; this one stays as it is.

## What renters get

Like Turo's and Airbnb's heart:

- A heart on every car card (home rows, search results), on the map popup and on the car page.
- Tapping it saves the car at once (optimistic UI); tapping again removes it. A failed request puts the heart back and
  says why.
- "Favourites" in the renter account menu and the heart in the header open `/favourites`: the saved cars, saved last
  first. Cars the host paused show "Not available right now", delisted ones "No longer listed"; they stay until the
  renter removes them.
- A visitor who taps a heart is asked to log in or sign up; after logging in the car is saved. Someone logged in to the
  host portal is told that favourites belong to a renter account.

## Where it lives (DDD)

Favourites is its own bounded context, not part of Renters or Listing:

| Option | Why not |
|---|---|
| Inside `renters` (`RenterAccount.favourites`) | Renters depends only on `shared` (project rule). Showing a favourite needs car data, which would make Renters depend on Listing, and every save would load and lock the whole account. |
| Inside `listing` (`Listing.savedBy`) | A listing would grow with every renter who saves it, and Listing would have to know renters. Listing is about what hosts offer. |
| Inside `booking` | Saving a car is not booking it; Booking's calendar would be locked for a click on a heart. |
| **New module `favourites`** | Chosen. Small, renter-side, owns its own tables, depends on Listing only (events plus one read-only query), nothing depends on it. Easy to extract into a "wishlist" service later. |

Ubiquitous language: a renter **saves** a car to their **favourites** and **removes** it. A car is **listed**,
**paused** or **delisted** (as Listing last said).

### Aggregates

- **`Favourite`** (table `favourites.favourites`): one per renter and car (`UNIQUE (renter_id, listing_id)`), so the
  "is this car saved?" question never needs a scan, and saving or removing touches one small row. `save` (first time),
  `saveAgain` and `remove` are idempotent: a double click, a retried request or an out-of-order optimistic toggle never
  fails. Removing is a state change (`status = REMOVED`, `removedAt`); saving again reuses the row (no hard deletes, full
  history in `favourites_aud`). Events: `CarFavourited`, `CarUnfavourited` (no listener yet; a future "N renters saved
  your car" for hosts would listen to them).
- **`Car`** (table `favourites.cars`, id = the listing id): Favourites' local copy of a listed car as its card shows it:
  `CarDetails` (name, cover thumbnail, city), daily price, and `CarStatus` (`LISTED`, `PAUSED`, `DELISTED`). The rule
  "only a car that is listed right now can be saved" is `Car.ensureCanBeSaved()`, called by `Favourite`. A saved car
  stays a favourite when it is paused or delisted, marked, so the renter sees what happened to it.

### Keeping the copy up to date (split-ready)

- Listing's events, handled by `favouritesListingEventsListener` in their own transactions: `CarListed` copies the car
  or relists it, `ListingSummaryChanged` and `ListingPriceChanged` update a known copy, `ListingPaused` and
  `ListingDelisted` mark it. `ListingBookingTermsChanged` is of no interest.
- Cars listed before this module existed have no `CarListed` the module could have heard. The first time a renter
  saves one, Favourites asks Listing's new open host service `listing.ListedCars` (read-only, answered from Listing's
  own data, one hop) through its own port `ICarDirectory`, implemented by the anticorruption layer
  `infrastructure.listing.ListingCarDirectory`. The copy is stored with the favourite in the same transaction
  (documented exception to one aggregate per transaction, like the local image copies). After a split only
  `ListingCarDirectory` becomes a REST client; the events go through the broker unchanged.
- No shared tables, no joins across schemas, no foreign keys to `listing`.

## API

RENTER only (`SecurityConfig`); a favourite is addressed by the car's listing id.

| Call | Answer |
|---|---|
| `GET /api/v1/favourites` | `FavouriteResponse[]`: `listingId`, `carName`, `thumbnailUrl`, `city`, `dailyPriceAmount`, `dailyPriceCurrency`, `carStatus`, `savedAt`; saved last first |
| `GET /api/v1/favourites/listing-ids` | `UUID[]`: only the saved cars' ids, to fill in the hearts |
| `PUT /api/v1/favourites/{listingId}` | `FavouriteResponse`; 404 when Listing knows no live car with that id, 422 when the car is paused or delisted |
| `DELETE /api/v1/favourites/{listingId}` | 204, also when it was never saved |

## Frontend

Feature `favourites` (the empty `favorites` placeholder renamed to the spelling used everywhere else):

- `favouritesSlice`: `viewer` (renter, host or visitor), `saved` (listing id → true), the Favourites page list, and
  the latest request per car, so an older failed toggle never undoes a newer one.
- `FavouriteButton` (the heart, used by `CarCard` and `CarGallery`) → `useFavouriteButton` → thunks `saveFavourite` /
  `removeFavourite` → server actions in `api/favouritesApi.ts`. The heart flips on `pending` and flips back on
  `rejected` with a toast.
- `loadFavouriteIds` runs once per page load (`useSavedFavourites`); for a visitor or a host it only records who is
  looking. A visitor's heart opens `FavouriteLoginDialog`; the car to save is kept in `sessionStorage` and saved after
  the login.
- `/favourites` (renter login, guarded in `proxy.ts`): `FavouritesView` with skeletons, empty state, error with retry,
  and an "Undo" toast after removing a car.

## Not built

- Several named lists (Airbnb's wish lists) and sharing a list.
- Telling hosts how many renters saved their car (listen to `CarFavourited` / `CarUnfavourited` later).
- Price-drop or "available again" emails for saved cars.
