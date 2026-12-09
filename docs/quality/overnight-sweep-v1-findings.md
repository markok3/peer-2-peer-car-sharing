# Overnight sweep v1: functional and visual findings (2026-12-09)

Marko asked (2026-12-09, before going to sleep) for agents to go through the whole application, find bugs and fix
them, and to review every visual layout, improve it where it helps and fix visual bugs. Six agents worked in parallel:
renter, host and staff **functional** sweeps, and renter/public, host portal and staff console **visual** sweeps.

## How it ran

- Worktrees, one branch per repo, nothing pushed:
  - backend `peer-2-peer-car-sharing-overnight`, branch `fix/overnight-sweep`;
  - frontend functional `peer-2-peer-car-sharing-frontend-overnight`, branch `fix/overnight-sweep`;
  - frontend visual `peer-2-peer-car-sharing-frontend-visual`, branch `fix/overnight-visual`;
  - staff console `peer-2-peer-car-sharing-staff-overnight`, branch `fix/overnight-sweep`.
- The app under test was the local k3s cluster (http://localhost:8070, built from main). Each frontend worktree ran a
  dev server behind a small local proxy that served the cluster's `/api/v1`, `/ws` and `/auth` on the dev server's own
  origin, so fixes could be checked hot-reloaded against the real API. Logins went through the cluster's Keycloak and
  the session cookie carried over (same host, same local `AUTH_SECRET`).
- Backend fixes could not be deployed to the cluster during the night (another session was redeploying it for Redis
  and rate limiting); they are compile-checked only.
- **Limits:** the cluster's services restarted many times during the night (probes failing under memory pressure on the
  laptop: k3s, six agents' browsers and three dev servers on 16 GB), so many flows could not be checked end to end. Each
  agent's log below says what was and was not verified.
- **Commits:** the auto-mode permission check refused `git commit` for part of the night (not for all agents, and not
  all the time). Fixes it refused are left as uncommitted changes in their worktree, with a patch per fix in the
  session scratchpad. The summary below marks which.

## Summary

**Committed** (on the sweep branches; merged into main where the merge note at the end says so):
- backend `f94a23d`: Spring MVC request errors (wrong method, missing parameter, wrong media type) answer 405/400/415
  instead of 500 (`GET /listings`, `GET /car-reviews` without `listingId`). Compile-checked only.
- frontend functional (`fix/overnight-sweep`): early-return refund accepts amounts like 4.35; refund estimate leaves the
  delivery fee out, as Booking does; host dashboard lists open early-return requests and the agreed return day; a
  delisted car can be listed again from My cars; new listings priced in EUR only (Payments settles only EUR); a
  cancelled trip no longer tells the renter "You weren't charged"; the review card appears right after "End trip";
  the renter account is linked on read if linking failed at sign-in; past trips latest first.
- frontend visual (`fix/overnight-visual`), host portal: dashboard tiles two by two on phones, settings tabs scroll to
  the open tab, capitalised intros while loading, single "No reviews yet", trip card photo height, solid calendar trip
  bars on phones, wizard step list folds on phones, host colours for portalled Radix layers, claim form no longer
  wider than the phone, listing photos two per row on phones, 9 before/after pairs in `docs/visual-sweep/v1-overnight/host/`.

**Fixed but not committed** (the permission check refused the commit; changes are in the worktree, patches in the
scratchpad):
- frontend functional: host account linked on read if sign-in linking failed (hosts API and dashboard); adding photos
  to a live listing retried while Listing hears they are processed; support case link to a car goes to My cars.
- frontend visual, renter/public: `cn` dropped design-system text sizes or colours (tailwind-merge config); branded
  404 and error pages; hero tagline readable on phones; car page known-damage error state; single "No reviews yet" on
  the car page; **/search below 1024 px never loaded results** (hidden map never reported its area); footer in two
  columns on phones; settings text cut off on phones; readable "service unavailable" errors; before/after screenshots.
- staff console: dialogs taller than the window scroll; the same `cn` text-size bug; case page, queue table, earnings,
  trip/claim headers and inspection photos at 1024 px; tabs and trip page at 390 px; audit log density and wording;
  X-Support-Case sent when opening an account from a case; requester status in words; outdated claims text.

**Needs Marko's decision**
- `/list-your-car`, `/how-it-works` and `/help` are linked from the header, footer and home page but are 404s.
- Search never sends the dates although the backend accepts `startDate`/`endDate`.
- A renter can't withdraw a pending booking request.
- Should hosts get a "Delist" action (the backend has `/delisting`)? Should the backend refuse non-EUR prices?
- Checkout shows a 404 for any failure; `/checkout/<carId>` without dates crashes ("Invalid time value").
- Reviews answers 409 when its own event and a page read open the review period at the same moment; it could re-read.
- Host trip page labels the full trip price "You earn" and leaves out the 20 % fee.
- Google Maps marker errors can take down a whole page (with the new error page: the page shows "Something went wrong").
- Stripe Connect embedded pages on host payouts show "error during authentication" on the cluster.
- Staff: `AccountEventsListener` updates cases even when the standing ignored a stale event; car, trip and claim reads
  don't send `X-Support-Case`; a `CaseControls` comment promises thread history entries that nothing writes; default
  audit log filter hiding its own "Read the audit log" rows; denser inspection comparison; dialogs in dark mode.
- Visual: account settings tabs cut off on phones (partly fixed by the host side's scroll), My cars buttons uneven,
  centred narrow detail pages vs full-width lists, wizard Back/Continue bar on phones, wizard sidebar truncating
  "Safety & quality standards", login page hides the Renter/Host tabs on desktop (`md:hidden`, only "Switch to host").

## Each agent's log

Severity, where, what, how found, and the commit or why it was not fixed. Kept as the agents wrote them.

---

### renter-functional


Backend fixes are compile-checked only (cluster can't be redeployed tonight).

#### Findings
- medium | shared GlobalExceptionHandler (all services) | Spring MVC request errors (405 unsupported method e.g. GET /api/v1/listings, 400 missing query param e.g. GET /api/v1/car-reviews, 415) fell into the catch-all and answered 500 "Unexpected error" (and logged as errors) | curl against :8070 | fixed in f94a23d

#### Seen elsewhere
- low | trip page, RequestEarlyReturnDialog (frontend models/earlyReturn.ts) | per-day refund estimate used total incl. delivery fee; backend Booking.pricePerChargedDay uses trip price only, so delivered trips showed too high an "at most" refund | code read | fixed in 08d124b (frontend)
- medium (needs decision) | search bar / /search | dates chosen in From/Until are never sent (useSearchForm: "Dates are not sent anywhere yet"); backend /listings/search supports startDate/endDate, so results include cars that are booked for the chosen days and the car page doesn't receive the dates | code read | not fixed: unbuilt feature, needs Marko's go-ahead
- low (needs decision) | trip page | a renter can't withdraw a pending REQUESTED booking (Booking.cancel only CONFIRMED); only the host's answer or expiry ends it | code read | product decision
- medium | trip page, TripStatusAlert (CANCELLED) | told the renter "You weren't charged." after a host or renter cancellation of a confirmed (= charged) trip | code read vs RefundPolicy | fixed in 7f71bd1 (frontend)
- medium | renter session after a failed login link (features/renters/api/rentersApi.ts) | if PUT /renters/me fails in the sign-in callback (503 while services restart), GET /renters/me is 404 for the whole session: settings, license check, checkout broken until next login (same gap host-functional found on the host side) | host-functional's note + code read | fixed in working tree (getMyRenterAccount links with PUT on 404); NOT committed: git commit refused by the session's permission classifier from here on; patch at scratchpad/renter-functional/patches/01-renter-relink-on-404.patch
NOTE: commits after 7f71bd1 are refused by the permission classifier; later fixes stay uncommitted in the worktrees and as patches in scratchpad/renter-functional/patches/
- low | /trips Past tab (features/booking/store/bookingSelectors.ts) | doc says latest first, but past trips kept the API's arbitrary order (BookingServiceImpl.bookingsOf doesn't sort) | code read | fixed in working tree, patch 02-renter-past-trips-latest-first.patch (uncommitted)
- low | /checkout/[carId] (features/listing/api/carBookingTermsApi.ts + checkout page) | any failure to read the listing (503 while a service restarts, 429 from the gateway rate limit) shows the 404 "not found" page instead of "try again"; there is no error.tsx anywhere in the app | seen while the cluster restarted | not fixed (needs an error state/boundary design)

#### Update 08:20 (live end-to-end run)
- Verified live through the UI on booking 4c86bad8 (RAV4, instant, saved Visa 4242): checkout and pay, trip page (pick-up spot shown once confirmed), check-in wizard with 8 generated JPEGs + dashboard + no damage, start trip, early-return request + withdraw (UI and API), chat text + photo + 👍 reaction (realtime notices arrived), check-out wizard, end trip, review form shown. Favourites save/list/remove, support unread, claims about-me, claim charges, reviews to-write: all 200/204 via API.
- CONFIRMED race (fixed, uncommitted, patch 03-trip-reviews-after-end-trip.patch): right after End trip, GET /trip-reviews/{id} answered 404 for ~1s after COMPLETED, then 409 once (Reviews opening the period from the event while the late read opens it too), then 200. The old hook asked once and hid the card on 404. useTripReview now retries 4 times with a growing delay (1.5s × try) for a trip whose return day is at most a day ago, on 404 or 409. TripView passes trip.endDate. tsc clean.
- Backend note for Marko: the 409 from the concurrent openLate vs BookingCompleted listener is an optimistic/unique conflict surfacing to the user; could be answered by re-reading instead of 409 (not changed: needs Reviews service change and redeploy).
- Not verified: request-mode, deposit, delivery and 3DS flows (all ana's public listings are instant, no deposit/delivery; changing her listings is off-limits), account settings changes (name/email/password not exercised to avoid touching demo logins), support case creation UI, mobile layouts. Cluster restarted all pods several times (0/1 Ready for minutes), so some runs were repeated.

- Committed after all on fix/overnight-sweep (frontend): 4ce3601 reviews retry after End trip, 15b99fc renter re-link on 404, dad1ced past trips latest first. Patches 01-03 are now redundant.

---

### host-functional


Format: severity | where | what | how found | status

- medium | host trip page, Accept early return dialog (features/booking/schemas/earlyReturnSchemas.ts) | "Use at most two decimals" refused ~11% of valid amounts (4.35, 1.15, 0.29...) because of floating point (x*100 !== round(x*100)), possibly even the prefilled max | code reading + node check | fixed in 86e7f50
- medium | /host dashboard "Needs your attention" (features/dashboard/store/dashboardSelectors.ts) | an open early return request (host must answer before the day passes, else it lapses) was never listed; and the agenda showed an accepted early return on the booked return day instead of the agreed day | code reading | fixed in 7db1822
- high | /host/vehicles My cars (features/listing/components/MyListings.tsx) | a DELISTED car had no action at all (no relist, no edit). Listing delists every car of a suspended host (HostServiceImpl.deactivate) and reinstatement doesn't relist, so a reinstated host's cars were stuck off the market although POST /listings/{id}/publication relists | code reading (backend + frontend) | fixed in c2d7647 ("List again" button)
- low | My cars | there is no "Delist" action for hosts (backend POST /listings/{id}/delisting exists; only Pause is offered) | code reading | not fixed: needs Marko's decision whether hosts should delist themselves
- medium | listing wizard, Availability step (AvailabilityStep.tsx CURRENCIES) | host can price a car in MKD/USD/GBP/CHF, but Payments only takes EUR (TripPayment.start), so such a car is listed and searchable but can never be booked | code reading | fixed in 53eb40b (select offers EUR only, keeps an old saved currency); backend Listing still accepts any currency: Marko may want the aggregate to refuse non-settlement currencies too (decision)
- low | all host pages when the session has ended | server actions are redirected by proxy.ts to /host/login which answers POST with 405; pages show "An unexpected response was received from the server." instead of sending the host to log in; thunks then store the raw Error object in Redux (non-serializable warnings) | crawl while the cluster was down | not fixed (cross-cutting auth plumbing)
- high | sign-up / first login (src/auth.ts linkLogin) | if PUT /hosts/me fails during the login callback (503 while a service restarts; cluster frontend log: "Could not link the host login to its account ... Service Unavailable"), the session has no account: GET /hosts/me is 404 for the whole session, the dashboard silently drops "Finish your host setup", settings and the wizard fail, until the next login | signed up overnight.host1 while accounts was restarting | fix in working tree (hostsApi.getMyHostAccount + dashboardApi link with PUT on a 404), commit pending verification
#### seen elsewhere
- renter side has the same linking gap: getMyRenterAccount (features/renters) never re-links after a failed PUT /renters/me at login (cluster log shows "Could not link the renter login" too) — for the renter agent
- RequestEarlyReturnDialog (renter) computes perDay from totalPriceAmount, which includes the delivery fee; Booking.pricePerChargedDay uses the trip price without it, so the renter's estimate is too high on delivered trips — for the renter agent
- medium | host support case thread (features/support/components/CasePanel.tsx) | a case about a car links to /host/vehicles/{id}, a route that doesn't exist (only .../setup, /damage, /delivery, /deposit) -> 404 | code reading + route listing | fixed in working tree (links to /host/vehicles), NOT committed: git commit started being refused by the session's permission classifier; patch saved at scratchpad/host-functional/patches/02-support-case-car-link.patch
NOTE: from here on commits are refused by the permission classifier; fixes stay uncommitted in the frontend worktree and as patches in scratchpad/host-functional/patches/
- medium | editing a live listing's photos (features/listing/hooks/useListingSteps.ts useCarPhotosStep.add) | the browser waits until Media says READY, then PUTs the photo ids at once; Listing learns the image is processed from Media's event through Kafka a moment later, and Listing.arrangePhotos refuses unprocessed photos on a live (ACTIVE/PAUSED/SUBMITTED) listing with 422 "a published listing can only show photos that finished processing" -> adding a photo to a live car fails intermittently (more under load) | code reading (frontend + Listing aggregate + relay) | fixed in working tree: retries the save for ~9 s on 422 for live listings; NOT committed (classifier), patch 03-live-listing-photo-retry.patch; not reproduced live (cluster down)

---

### staff-functional


Test accounts (own, password overnight-pass-123): overnight.sf.renter1@example.com (Sven), overnight.sf.renter2@example.com (Rita),
overnight.sf.host1@example.com (Hana), overnight.sf.host2@example.com (Hugo, now TERMINATED by the test).
Cluster note: pods restart often tonight (load avg ~14), long stretches of gateway 503s; flows retried when up.

COMMITS BLOCKED: `git commit` in the staff worktree was refused by the Claude Code auto-mode classifier (twice), so the
fixes are NOT committed. They are in the staff worktree's working tree (unstaged) and as patches, apply in order with
`git apply`: /private/tmp/claude-501/s/370434029480/scratchpad/staff-functional/patches/staff-0{1,2,3,4}-*.patch
(each also applies cleanly on top of HEAD + the previous ones; tsc --noEmit passes).

#### Findings

- low | staff console, case page requester panel + account page (`staffCasesApi.getRequester`, `accountsApi.getAccount`) | reading a requester's account from a case was recorded in the staff audit log without the case (`X-Support-Case` only sent on changes), although the page says what you do is recorded for the case | account page "Staff history" (VIEW row, Case: None) | not committed (blocked), patch staff-01; verified on the dev server: the VIEW row now carries the case id
- low | case page requester panel (`RequesterPanel.tsx`) | account status shown as raw enum ("ACTIVE") | screenshot | not committed (blocked), patch staff-02
- low | audit log page (`audit/models/StaffAction.ts`) | only account/support actions had wording; car, trip, payment, deposit, inspection, claim, balances, review and media actions showed as "GET listings · view" etc. | compared with every `/api/v1/admin/**` mapping | not committed (blocked), patch staff-03
- low | claims queue intro (`ClaimsView.tsx`) said "Settlement is arranged by support for now" (stale since claims v2/v3 + deposits); INTERNAL queue description left out damage claims | reading | not committed (blocked), patch staff-04
- ok | support case flow: open (renter), internal note with photo, reply then pending, requester reads/replies (reopens to OPEN, SLA restarts), staff solves, requester rates 4, stats 4.0 / 1 rating, SOLVED queue shows the rating | API + console
- ok | suspend renter r2 from case f7f33f3d via the console: account SUSPENDED with restriction, audit CHANGE row has the case id, case gets the system line and requesterAccountState SUSPENDED (on all her cases); r2 can still open cases and an APPEAL (HIGH); console warns the decider on the appeal; reinstate from the appeal case clears the state on all cases
- ok | terminate test host h2 (admin is SUPERVISOR): TERMINATED with appeal deadline; terminated host gets 422 "you can only appeal" for other topics, APPEAL accepted
- ok | contracts by reading: cases/entries/stats/macros, accounts, cars (StaffListingResponse, CarDamageResponse), trip cancel/goodwill, claims, audit log (StaffActionResponse), inspections (TripInspectionResponse). No drift.
- note | car/trip/claim page reads don't send X-Support-Case (thunks take plain ids); only account reads fixed | not fixed: small refactor, same pattern as staff-01
- note | `CaseControls` comment says assignee/priority/status changes are written to the thread history; no entry is written (code comment only) | not fixed
- note | `AccountEventsListener.changed` marks cases even when `RequesterStanding` ignored a stale event | not fixed: likely intended (idempotent), Marko to confirm

#### Not verified (cluster down / no test data)
- Macros create/edit/retire, opening a case for a requester from the console, MINE/WAITING/CLOSED/INTERNAL queues in the UI.
- Car remove/restore: test host h1 can't be activated (Stripe payout onboarding stays ONBOARDING), so no own listing.
- Trips cancel-by-support, goodwill refund, inspections view, claims decide/notes: no own trip (needs an active host's listing).

#### Seen elsewhere

---

### renter-visual


Worktree: ~/IdeaProjects/peer-2-peer-car-sharing-frontend-visual (fix/overnight-visual). Dev: http://localhost:3300.

#### Findings

NOTE: `git commit` is refused by the auto-mode permission classifier in this session, so every fix is left
UNCOMMITTED in the worktree (and as a patch in scratchpad/renter-visual/patches/). Suggested commit message per fix below.

- HIGH (shared, both sides) src/lib/utils.ts `cn`: tailwind-merge treats the design-system sizes (text-body-sm,
  text-caption, text-label, text-h1..h4, text-price...) as colours, so `cn("text-muted-foreground","text-body-sm")` drops
  the colour and `cn("text-caption","text-muted-foreground")` drops the size (verified with node). Affects every shadcn
  component given a size class (Badge, CardTitle, FieldLabel in checkout's claim-consent line, ItemTitle...). Fixed with
  extendTailwindMerge font-size group. Visible side effects (all intended by the original classes): the header wordmark "Carlo" (BrandLogo `cn("text-h4 font-bold", "text-secondary")`) now really is h4 size on both sides; home hero tabs get text-body; the compact search input would have become 14 px on phones (iOS zooms inputs < 16 px), so SearchBar compact is now `text-body md:text-body-sm` in the same patch. UNCOMMITTED; msg "Teach cn the type scale so a text size never drops a text colour"; patch 01.
- MEDIUM 404 (every unknown URL, both sides): Next.js' default black/white 404, no brand, no theme, no way back.
  Added src/app/not-found.tsx on a new shared src/components/layout/StatusPage.tsx (BrandLogo header, shadcn Empty, Back to home / Find a car). Screens
  docs/visual-sweep/v1-overnight/renter/not-found-*. UNCOMMITTED; msg "Show a branded 404 page instead of Next.js' plain one"; patch 02.
  (host-visual may want a host-portal not-found inside the sidebar layout.)
- MEDIUM header "Become a host" (/list-your-car), footer "How it works", "Get help", home promo "How hosting works"
  link to pages that don't exist (404). not fixed: building those pages is a feature -> needs Marko's decision.
- LOW home hero (light+dark, worst at 390): the "Peer-to-peer car sharing" eyebrow (pink-200) sits on the bright
  orange top of the photo and is nearly invisible on mobile; headline top line weak too. Eyebrow now a translucent navy
  pill, overlay stronger at the top below sm (desktop unchanged); hero tabs px-2 on mobile so "Family" isn't clipped now
  that text-body applies (it was silently dropped by the cn bug). UNCOMMITTED; msg "Make the hero's tagline readable on
  the photo"; patch 03; screens home-hero-*.
- MEDIUM car page "Known damage" (and checkout damage step uses the same data): when GET /car-damages fails (Trips 503
  tonight) the section shows its skeleton forever. Added a failed flag in the inspections slice + "couldn't be loaded /
  Try again" alert. UNCOMMITTED; msg "Show a retry when a car's known damage can't be loaded"; patch 04. Error state
  checked by reading only (Trips came back before I could screenshot it).
- LOW car page reviews: empty state said "No reviews yet" twice (heading + text). Text now "Renters review the car and
  its host after their trip." UNCOMMITTED; msg "Say 'No reviews yet' once on the car page"; patch 05.
- HIGH /search at < 1024 px (mobile + tablet, cluster too): the list stays on "Finding cars..." skeletons forever. The
  map aside is `hidden` (display:none) in list view, the Google map never fires `idle`, so useResultsMap never reports
  the area and no search runs. Fixed: below lg the list view keeps the map laid out but `invisible -z-10
  pointer-events-none` (desktop unchanged). Also heading "0 cars available" over an error -> "Search results". Found by
  screenshot at 390 on cluster + dev. UNCOMMITTED; msg "Load search results on phones and tablets"; patch 06.
  (functional, but found via mobile layout; renter-functional may also touch this file.)
- LOW footer (every renter page, 390): the four link columns stacked into one ~1000 px column. Now two columns below md
  (brand spans both), bottom links wrap. UNCOMMITTED; msg "Lay the footer's links out in two columns on phones";
  patch 07; screens footer-dark-390-*.
- MEDIUM no error boundary anywhere: a page that throws while rendering shows Next.js' bare "Application error"
  screen. Added src/app/error.tsx (StatusPage, "Try again" = Next 16 `retry()`, "Back to home"). Applies to both
  sides (host-visual may prefer a host/(portal)/error.tsx inside the sidebar). UNCOMMITTED; msg "Show a branded error
  page with Try again when a page crashes"; patch 08 (needs 02's StatusPage).
- LOW Settings > Login and security at 390 (renter and host, shared auth feature): the two-step verification text was
  cut to "Ask for a code from an authenticator app (like..." by Item's default line-clamp-2. Now line-clamp-none.
  UNCOMMITTED; msg "Show the whole two-step verification sentence on phones"; patch 09.
- INFO checked and fine (light, 1366 + 390): trips (empty), inbox (empty), favourites (empty), resolution centre
  (empty), account profile/security/payments, car page, search desktop. Account tabs scroll sideways at 390 (last tab
  cut at the edge, no fade): acceptable, could get a fade -> minor.
- MEDIUM every error alert on both sides while a service is down: users read "TypeError: fetch failed" (server-side
  fetch threw) or "Service Unavailable" (gateway/ingress 5xx with a plain-text body), e.g. Settings > Driver's license,
  Payments, search. src/lib/api/httpClient.ts now says "We couldn't reach our servers. Please try again in a moment."
  (and logs the cause on the server) and, for a 5xx without our JSON message, "This part of the service is not
  available right now. Please try again in a moment." (same words the gateway's own 503 uses). Status/error fields
  unchanged. UNCOMMITTED; msg "Say in words when the API is down instead of 'TypeError: fetch failed'"; patch 10;
  screens api-error-message-light-390-*. (Some error alerts, e.g. driver's license, have no Try again button.)
- INFO cluster: from ~00:30 the gateway answered 503 for search, bookings, renters/me and conversations for a long
  stretch (Redis/rate-limit redeploy by the other session), so logged-in pages could only be checked later/partly.
- INFO login (Keycloak theme, cluster): at >= md the Renter/Host tabs are `md:hidden` on purpose
  (keycloak-theme/src/login/components/AuthShell.tsx:63,138: "On small screens the panel is hidden and a Renter/Host
  toggle sits above the form"); on desktop the navy slider panel's "Switch to host" is the switch. Intended, works in
  light + dark at 1366/1440/1600 and at 390. Only nit: on desktop nothing on the form side says you can switch; the
  "Renter account" pill could become a link/toggle -> needs Marko's decision. Not changed (theme can't be deployed tonight).

#### Needs Marko's decision
- /list-your-car, /how-it-works, /help are linked from the header, footer and home promo but don't exist (404).
- Login theme: no visible "renter/host" hint on the form side at >= md (only the slider panel's "Switch to host").
- Account settings tabs at 390 scroll sideways with the last tab cut at the edge; a fade or a select would read better.

#### Not checked (cluster API down for most of the night: ingress "no available server" / 503)
- Trip page in its states, check-in/check-out wizard, conversation view, support case thread, checkout with dates
  (Bo had no trips; Stripe booking not attempted), most dark-mode logged-in pages. Error state of Known damage and
  error.tsx were checked by reading code + tsc only.

#### Seen elsewhere
- HIGH (renter-functional) /checkout/<carId> without ?start&end (e.g. typed or old link) crashes: RangeError "Invalid
  time value" in booking/models/tripDates.ts formatLongTripDate from CheckoutView.tsx:58. Should redirect to the car
  page or show "pick your dates". Not fixed by me (functional); error.tsx now at least shows a branded page.

---

### host-visual


Worktree: ~/IdeaProjects/peer-2-peer-car-sharing-frontend-visual (fix/overnight-visual)

#### Findings

Note: the k3s cluster crash-looped (gateway/services restarting, load avg 15-18) for long stretches from 07:15 on, so many
captures show "Service Unavailable"; I captured in the windows when it was up.

- medium | /host and /host/performance at 390 px (features/dashboard StatTiles) | the four headline tiles stack one per row, ~570 px of tiles before "Needs your attention" on a phone | screenshots | fixed in 3560ac3
- low | /host/settings/* and /account/* at 390 px (components/settings/SettingsNav, shared with renter) | tab row scrolls sideways and a deep link to Payouts opens with the active tab cut off at the right edge | screenshot settings_payouts-dark-390 | fixed in fff8004 (shared component, small hook)
- low | /host/vehicles/[id]/delivery and /deposit (DeliverySettings, SecurityDepositSettings) | while loading or on error the description starts lowercase ("bring the car...", "ask renters...") because the car-name prefix is missing | screenshot | fixed in f62c51f
- low | /host/vehicles cards | 5-6 outline buttons of different widths wrap raggedly (2-2-2 at 390, uneven at md) | screenshot | not fixed: acceptable; a tidier action menu is a design choice (see decisions)
- low | /host/reviews empty | "No reviews yet" twice (summary card + empty state) | screenshot | fixed in 6a82d1e (summary card only once there are reviews; dashed empty like the other host empties)
- medium | /host/trips and /trips (booking TripCard, shared with renter) | at 390 px the 4:3 thumbnail stretches to the card text's height, leaving a grey block under the photo | screenshot trips-light-390 | fixed in 9c77116
- medium | /host/calendar at 390 px (hostCalendarDays bar tones) | on phones the trip bar is a 6 px line without the name in the soft fill (#f0f9ff on white): nearly invisible in light mode | screenshot calendar-light-390 | fixed in 1ebea7e (solid status colour below sm)
- medium | /host/vehicles/[id]/setup at 390 px (ListingWizard) | the 8-step list (~500 px) sits above every step, so each step opens with the form below the fold | screenshot listing-wizard-dark-390 | fixed in 998eb5e (shadcn Collapsible "All steps" under the progress bar below lg; desktop unchanged; skeleton matches)
- high | whole host portal (globals.css .mode-host) | everything Radix portals into <body> (phone sidebar sheet, dialogs, dropdown menus, popovers, toasts) is outside the layout's .mode-host, so on phones the sidebar logo, Host badge and unread badge are renter pink and dialog primary buttons are pink instead of host sky blue | screenshot sidebar-mobile-dark-390 | fixed in 4e2cb10 (:root:has(.mode-host) also sets the host tokens). NOTE: the :3300 dev server's CSS worker died ("Worker terminated ... JS heap out of memory", next-visual.log l.3142), so it still serves the old CSS; the "after" shot was taken with the new rule injected. A dev-server restart (lead) shows it for real.
- medium | /host/claims/new at 390 px (FileClaimView) | the visually hidden file input is `sr-only` but keeps Input's `w-full`, so it sticks out 6 px and the whole page scrolls sideways | playwright scrollWidth 396 > 390, element probe | fixed in a4ee42f (`hidden`, as Messages/Support do; Add photos still opens the picker, checked)
- low | listing wizard photos step at 390 px (CarPhotosStep) | one photo per row, each ~360 px tall, so 2 photos fill two screens and 20 would be a very long scroll | screenshot listing-photos-light-390 | fixed in 1cc3fe0 (two per row on phones)

#### Needs Marko's decision

#### Seen elsewhere
- medium (renter-visual's new src/app/error.tsx) | /host/trips/[id] on :3300 | Google Maps marker errors ("Cannot read properties of undefined (reading 'getRootNode')", maps marker.js) now sometimes replace the whole host trip page with the global "This page couldn't be shown" error page | seen in playwright runs and next-visual.log l.3514
- info | :3300 dev server | CSS worker out of memory (next-visual.log l.3142): globals.css changes are not recompiled until the dev server restarts
- medium (functional/config) | /host/settings/payouts (Stripe Connect embedded components) | the notification banner and payouts components render "Something went wrong. There was an error during authentication." in both themes on the cluster and :3300 | for host-functional / likely the account session or publishable key
- medium (functional, host trip page) | features/booking/components/TripView.tsx ~l.327 | host's trip page labels the renter's total "You earn" (EUR 90 for a 2x45 trip) although the host gets the total minus the 20 % platform fee (Earnings/Balances show the net) | seen on /host/trips/4c86bad8... | for host-functional

---

### staff-visual


Worktree ~/IdeaProjects/peer-2-peer-car-sharing-staff-overnight, branch fix/overnight-sweep, dev server :3001.

#### Findings

NOTE: `git commit` is refused for this agent by the Claude Code auto-mode permission classifier, so every fix below is
left UNCOMMITTED (unstaged) in the worktree; the files are listed per fix so the lead (or Marko) can commit them.

- high | every dialog (src/components/ui/dialog.tsx) | DialogContent had no max height: "Open a case" is 812 px tall, so
  on a 768/800 px high laptop its title, close button and "Open case" button were off screen and unreachable (no
  scroll). Found by opening it at 1024x768 and measuring the box (y=-22). Fixed (uncommitted): `max-h-[calc(100dvh-2rem)]
  overflow-y-auto overscroll-contain`. Files: src/components/ui/dialog.tsx,
  docs/visual-sweep/v1-overnight/open-case-dialog-{light-1024,dark-1440}-{before,after}.png
- medium | case queues (/) and claims queue (/claims) at 390 px | the queue tabs wrap to two rows but the tab list
  keeps its fixed 40 px height (`h-auto` lost to the base `group-data-[orientation=horizontal]/tabs:h-10`), so the
  second row (Internal, Solved, Closed / Decided, Withdrawn, All) spilled out of the pill and touched the table. Found
  on a 390 px screenshot. Fixed (uncommitted): `flex-wrap group-data-[orientation=horizontal]/tabs:h-auto *:h-8`.
  Files: src/features/cases/components/QueueView.tsx, src/features/claims/components/ClaimsView.tsx,
  docs/visual-sweep/v1-overnight/case-queue-tabs-light-390-{before,after}.png
- low | case queues stats strip (StatsStrip) at 1440 | the "Satisfaction, 30 days (0)" label wrapped to two lines
  in the 7-column row, so its value sat lower than every other tile's and "No ratings" was the widest value. Fixed
  (uncommitted): label "Satisfaction", value "None yet" / "4.5 / 5", the count and window as a caption under it.
  Files: src/features/cases/components/StatsStrip.tsx, docs/.../case-queue-stats-light-1440-{before,after}.png
- high | whole console (src/lib/utils.ts `cn`) | plain tailwind-merge took the design system's type sizes
  (`text-caption`, `text-body-sm`, `text-h4`, ...) for colours, so whenever `cn()` got a size and a colour the size was
  dropped: chat bubbles, author names, the reply-due line, status lines and the sidebar wordmark rendered at 16 px
  instead of 12/14/20 px. Found comparing the case thread's sizes with the classes in EntryItem/CaseDetail. Fixed
  (uncommitted) with the same `extendTailwindMerge` font-size group the main frontend already has. Files:
  src/lib/utils.ts, docs/.../case-thread-type-light-1440-{before,after}.png
- medium | case page at 1024 px (CaseDetail, EntryComposer) | with the 20rem side panel the conversation was only
  ~370 px wide: subject cut to "Overnight test: cann...", bubbles three words a line and "Send reply" wrapped onto its
  own line under the status select. Fixed (uncommitted): side panel 17rem at lg, 20rem from xl; the "Then: ..." select
  w-48 below xl. Files: src/features/cases/components/CaseDetail.tsx, EntryComposer.tsx,
  docs/.../case-layout-dark-1024-{before,after}.png (the before/after show slightly different entries: the
  functional agent was working the same case)
- low | car, account and trip pages (RelatedCases, AccountCases, HostCars, DamageHistory, TripList, ClaimList) | each
  empty sub-list was a full-size 212 px dashed empty state (same as a whole page's), so a new car's page was four big
  empty boxes. Fixed (uncommitted): `gap-3 md:p-6` on these sub-list empty states only (page-level ones unchanged).
  Files: the six components above, docs/.../car-page-light-1440-{before,after}.png
- low | host account page, Earnings and payouts (HostMoneyView) | used `text-h5`, which the theme doesn't define, so
  the "Earnings" / "Payouts" headings and the four balance amounts rendered as plain body text. Fixed (uncommitted):
  headings `text-body-lg font-semibold`, amounts `text-h4`. File: src/features/earnings/components/HostMoneyView.tsx
- medium | case queues table at 1024 px (CaseTable) | the subject column kept its full text width and Assignee showed
  from lg, so the table was wider than the 704 px content area: "Reply due" was clipped to "Repl" / "in 8" behind the
  rounded border (horizontal scroll that nothing hinted at); at 390 px it was worse. Fixed (uncommitted): the Case cell
  takes the remaining width and truncates (`w-full max-w-0`), Assignee shows from xl. Also applies to the case lists on
  account, car and trip pages. Files: src/features/cases/components/CaseTable.tsx,
  docs/.../case-queue-table-light-1024-{before,after}.png
- medium | host account page at 1024 px, Earnings and payouts (EarningsTable, HostMoneyView) | five fixed-width
  money/status columns left the Trip column ~95 px, so "Toyota RAV4 2022" and its dates wrapped over five lines; the
  balance's four figures were squeezed into the 2fr column (hints over 3-4 lines). Fixed (uncommitted): money columns
  size to their content, status w-32; balance grid 2 columns at lg, 4 from xl. Files:
  src/features/earnings/components/EarningsTable.tsx, HostMoneyView.tsx,
  docs/.../host-page-dark-1024-{before,after}.png (before already has the text-h5 fix) and
  docs/.../host-money-light-1440-{before,after}.png (text-h5)
- medium | trip page (InspectionsCompare, TripDetail, ClaimDetail) | inspection photos stretched to the full column
  (each ~300x225 at 1440 px), so eight slots made the card ~1600 px tall; at 1024 px the title shared its row with four
  action buttons and broke over two lines ("Toyota RAV4 / 2022"); at 390 px the "Not started" badge pushed the page
  5 px wider than the screen. Fixed (uncommitted): photo columns at most 14rem, the summary line wraps, the title/actions
  row goes side by side only from xl (same on the claim page). Files: src/features/trips/components/InspectionsCompare.tsx,
  TripDetail.tsx, src/features/claims/components/ClaimDetail.tsx, docs/.../trip-inspections-{light-1440,dark-1024}-{before,after}.png
  (the renter added the dashboard photo between before and after)
- low | audit log at 1024 px (AuditTable, also the staff history on account/car pages) | When and Who reserved 160 px
  each and About showed from lg, so "What" was ~190 px and every row put the kind badge and the action on separate
  lines (rows 2-3x taller). Fixed (uncommitted): When/Who size to content, About from xl. File:
  src/features/audit/components/AuditTable.tsx, docs/.../audit-log-light-1024-{before,after}.png

#### Needs Marko's decision
- Inspections side by side are still one row per slot (8-9 rows of ~170 px). A denser layout (e.g. pairs in a 2-up
  grid, or a slot picker with one large pair) would halve it, but changes the comparison design.
- Dark-mode dialogs use `bg-background` (#0e0e2c), the same as the page, so they stand apart only by border and
  overlay; `bg-popover`/`bg-card` would lift them. Left as shadcn's default to stay in sync with the main app.
- Self-referential "Read the audit log" entries fill most of the audit log (every page load and filter is recorded);
  a default filter hiding the log's own reads would make it far more useful (product/compliance decision).

#### Not verified
- Claims queue with claims and the claim page (no damage claim exists on the cluster tonight), the deposit card, and
  dialogs with validation errors shown. The dialog height fix covers their overflow regardless.

#### Patch
- All my changes as one patch (my hunks only, except src/features/claims/components/ClaimsView.tsx, which also holds
  staff-functional's description change): scratchpad/staff-visual/staff-visual.patch. `npx tsc --noEmit` passes.

#### Seen elsewhere
