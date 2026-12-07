# Reviews v1: how Turo and Airbnb handle reviews (research)

Checked on 2026-12-07 against the official help pages listed at the end. Where a page did not answer a question it is
marked *unverified* rather than filled in from memory. The design that follows from it is in
`reviews-v1-plan.md` (same folder).

Two common assumptions turned out to be wrong:
- **Turo's review window is 10 days, not 14.** Airbnb's (homes) is 14 days.
- **Turo's All-Star Host has no "4.9 average" rule.** It is based on the share of trips rated 5 stars.

## 1. When a review can be left

| | Turo | Airbnb (homes) |
|---|---|---|
| Opens | Guests from 3 hours before the trip ends; hosts once the trip is completed [T-guest, T-host] | On checkout day, for both [A-13] |
| Window | 10 days after the trip ends, no extensions [T-guest, T-host] | 14 days after checkout [A-13] |
| Editing | None: once submitted it can't be edited or removed, not even by support [T-host, T-guest] | Editable until published [A-13]; afterwards the author may only remove it, within 30 days [A-2673, A-548] |
| Cancelled trips | Not stated for guests (*unverified*); a review of a trip that did not take place is removed [T-remove-h] | Cancelled before check-in: nobody can review. Cancelled on or after check-in day: some can be reviewed [A-13, A-368] |

A host who submits only stars on Turo cannot add the text later [T-host].

## 2. Who reviews whom, and where the review lives

- **Turo:** the guest rates the trip; the review shows on the host's **vehicle listing** [T-guest]. All-Star metrics are
  per host across all cars, so ratings are also counted per host [T-allstar]. The host's review of the guest is
  optional and goes on the guest's profile [T-guest, T-impact].
- **Airbnb:** the guest's review is attached to the **listing**; its ratings feed both the listing's and the host's
  rating [A-13]. The host's review of the guest is optional; its public text goes on the guest's profile [A-3287].

## 3. Double-blind reveal

Both platforms publish the two reviews **together**: when both sides have submitted, or when the window ends,
whichever comes first [T-guest, T-host, A-13]. Until then neither side can read the other's review, so a review can't
be written in reaction to the other one.

## 4. What a review contains

| | Turo | Airbnb |
|---|---|---|
| Guest → host/car | Overall 1–5 stars; categories cleanliness, communication, convenience, listing accuracy, maintenance [T-guest] | Overall 1–5 stars (its own rating, **not** the average of the categories) plus cleanliness, accuracy, check-in, communication, location, value [A-1257] |
| Text | Required for 1–4 stars, at least 25 characters; optional for 5 stars [T-guest] | A public review is required |
| Host → guest | 1–5 stars; text required for 1–3 stars; no categories [T-host, T-impact] | 1–5 stars on cleanliness, house rules, communication; the overall is their average; public review required if the host reviews [A-3287] |
| Private parts | Not mentioned (*unverified*) | Category stars and notes to the host are visible only to the host and Airbnb [A-13]; hosts may add a private note to the guest [A-3287] |
| Length limits | Not published | Not published |

## 5. Who can see what

- **Turo:** written reviews are public on the listing and profile; star-only ratings are not shown publicly (hosts see
  them in their business pages) [T-respond]. Other hosts see a guest's ratings once the guest books with them; unrated
  trips are left out of the guest's average [T-impact].
- **Airbnb:** anyone can read published public reviews and overall ratings [A-13]. A listing's average shows only
  after **3** ratings; category averages show next to the reviews [A-1257, A-13]. Removed reviews leave the averages
  [A-13]. Detailed and averaged guest ratings are visible to hosts **only when that guest requests or books** with
  them; the guest's public review text is visible to anyone [A-3287].

## 6. Responses

- **Turo:** hosts may respond to written reviews (not to bare ratings) [T-respond], within 30 days (*search snippet of
  T-host only*); no changes after submitting [T-respond]. Whether guests may answer hosts is not covered.
- **Airbnb:** both sides may respond to the review about them; the response is posted at once under the review
  [A-32]. Time limit and editing are not stated on the main site (*unverified*).

## 7. Moderation and removal

- **Turo** generally does not remove reviews ("a strong marketplace requires honest feedback"); disagreeing is no
  reason [T-remove-h]. It removes reviews of trips that did not happen, extortion, profanity, incentivised reviews,
  personal information (addresses, phone numbers, last names), and on a late request [T-remove-h, T-remove-g]. One
  request through a form, the decision is final. **When a host cancels, Turo posts an automated review on the
  listing** [T-remove-h, T-cancel], which only Power and All-Star Hosts may answer [T-respond].
- **Airbnb** removes irrelevant, fake, deceptive or biased reviews, extortion, reviews by competitors, narrowly
  defined retaliation, and content-policy breaches (discrimination, explicit, harmful, illegal) [A-2673]; not
  disagreement with the stars [A-2673]. No pre-moderation; disputes through a form [A-548, A-13]. After a removal the
  author can't write a new one for that stay [A-2673]. Automated reviews of host cancellations: probably discontinued
  (*unverified*).

## 8. Effect on standing

- **Turo All-Star Host** (quarterly, last 365 days) [T-allstar]: 20+ completed trips (or 80 trip days over 5 trips);
  5-star rate ≥ 85 % of completed trips (unrated ones count); maintenance and cleanliness 5-star rate ≥ 80 % each;
  cancellation rate ≤ 3 %; no active policy violations. Benefits: better search placement, a badge and filter, waived
  cancellation fee. Cancellations hurt placement and can lead to removal [T-cancel].
- **Turo guests:** a host's rating of 3 stars or less blocks that guest from booking with that host again; guests who
  consistently get low ratings are removed [T-impact].
- **Airbnb Superhost** (quarterly, last 12 months) [A-829]: 10+ stays (or 3 stays totalling 100+ nights), overall
  rating 4.8+, cancellation rate < 1 %, response rate ≥ 90 %. Repeated low ratings lead to warnings, suspension or
  removal (thresholds not published). Review data feeds search and "Guest favourites" [A-13].
- **Airbnb guests:** hosts use guest ratings to decide on requests; they also count for Instant Book requirements
  [A-3287].

## 9. What this means for us (input to the plan)

1. Open the review period when the trip ends (`BookingCompleted`); a fixed window from then, no extensions. 14 days
   (Airbnb) sits between Turo's 10 and a month.
2. No reviews for cancelled, declined or expired bookings. Turo's automated "host cancelled" review: later, better
   shown as a reliability figure than as a fake review.
3. Double-blind: both reviews hidden until both are written or the window ends, then published together. The rule
   spans both reviews, so both belong to one aggregate per trip.
4. Editable until published, frozen afterwards (Airbnb). No self-removal in v1.
5. Renter → car and host: overall 1–5 stored on its own, plus Turo's five categories (cleanliness, maintenance,
   communication, convenience, accuracy). Text required for 1–3 stars (at least 25 characters), at most 1,000.
6. Shown on the car's page; also counted per host. Category stars stay private to the host; the public sees the
   overall average and category averages. The average shows only from 3 reviews, otherwise "New". One decimal.
7. Host → renter: optional; overall plus cleanliness, rules followed, communication. Visible to the renter and to a
   host only when that renter requests or books one of their cars. No public renter page in v1.
8. One reply per review, by the reviewed host, after publication, within 30 days, never edited.
9. Moderation: removal by staff with a reason (state change, never a delete; removed reviews leave the averages).
   Reports from users and staff screens later.
10. Later: All-Star style badge and search ranking by rating, blocking a renter a host rated ≤ 3, private notes,
    review translation, renters replying to hosts.

## Sources

- T-guest: https://help.turo.com/en_us/how-to-rate-and-review-a-trip-guests-ByTKNVgEq
- T-host: https://help.turo.com/en_us/writing-and-responding-to-reviews-SJhhHEx49
- T-impact: https://help.turo.com/en_us/impacts-of-rating-and-reviewing-guests-hosts-S1cS7K_Ofg
- T-respond: https://help.turo.com/en_us/how-to-respond-to-reviews-left-by-guests-hosts-B1XyWKOdze
- T-remove-h: https://help.turo.com/en_us/how-to-request-removal-of-a-rating-or-review-hosts-BkieWw18c
- T-remove-g: https://help.turo.com/en_us/how-to-request-removal-of-a-rating-or-review-guests-H1e7FqjKle
- T-cancel: https://help.turo.com/en_us/canceling-a-trip-with-your-guest-hosts-HkkzLVlE5
- T-allstar: https://help.turo.com/en_us/all-star-host-program-r18TBExV5
- A-13 (Reviews for homes): https://www.airbnb.com/help/article/13
- A-1257 (Ratings for homes): https://www.airbnb.com/help/article/1257
- A-3287 (Your reviews from hosts): https://www.airbnb.com/help/article/3287
- A-32 (Responding to a review): https://www.airbnb.com/help/article/32
- A-2673 (Reviews Policy): https://www.airbnb.com/help/article/2673
- A-548 (Review disputes): https://www.airbnb.com/help/article/548
- A-368 (Reviewing after a host cancelled): https://www.airbnb.com/help/article/368
- A-829 (Superhost): https://www.airbnb.com/help/article/829
- A-990 (Host cancellation policy): https://www.airbnb.com/help/article/990
