# Booking a car, v4: happy-flow scenarios, licence checked without staff

Scenarios only. Change since v3: there is no staff; the ID verification provider alone decides whether a licence
is verified, and renters never type licence details. Changes in v3, since v2: the driver's licence is checked automatically by an ID verification provider; no
trip quote; booking requests no longer hold dates, so several renters can request overlapping dates; the renter
starts and ends the trip; hosts block dates on a calendar. How to build it: `booking-happy-flow-v4-implementation-plan-no-staff.md`.

```gherkin
Background:
  Given host "Ana" is an active host
  And Ana's car "VW Golf 2019" is listed in Skopje at 40 EUR per day
  And the car's availability is: 1 day advance notice, trips of 2 to 30 days
  And renter "Bojan" has a verified driver's licence valid until 2030-01-01
  And today is 2027-03-01
```

## Renters

```gherkin
Feature: Automatic driver's licence check
  As a renter I verify my driver's licence myself, in a minute, so that I can book straight away.
  Nobody at the company checks licences: the ID verification provider's decision is final.

  Scenario: Marta starts the licence check
    Given Marta's licence is not verified
    When Marta starts the licence check
    Then a check is opened with the ID verification provider
    And Marta is shown the provider's capture flow for both sides of her licence and a selfie

  Scenario: The provider approves the licence
    Given Marta finished the capture flow
    When the provider reports the check as approved
      with licence number "MK1234567", issued on 2015-06-01, valid until 2030-01-01
    Then Marta's licence is verified, valid until 2030-01-01
    And "DriverLicenseVerified" is published
    And Booking records that Marta may rent until 2030-01-01
    And Marta's verification page shows "Licence verified"

  Scenario: Only a valid driver's licence verifies the renter
    Given Marta finished the capture flow with her ID card instead of her driver's licence
    When the provider reports the check as approved for an ID card
    Then Marta's licence is not verified
    And Marta's verification page asks her to check again with her driver's licence

  Scenario: The provider asks Marta to try again
    Given Marta finished the capture flow
    When the provider reports that the photos were not good enough
    Then Marta's licence is not verified
    And Marta's verification page asks her to check again, with the provider's hint
    And when she checks again and the provider approves, her licence is verified

  Scenario: The provider takes longer to decide
    Given Marta finished the capture flow
    When the provider reports the check as in review
    Then Marta's verification page says "We're still checking your licence"
    And the provider's next decision settles it, with nobody at the company involved

  Scenario: The same result arriving twice changes nothing
    Given Marta's licence was verified by check "chk-1"
    When the provider reports check "chk-1" as approved again
    Then nothing changes and no event is published

  Scenario: Marta verifies her licence during checkout
    Given Marta's licence is not verified
    When Marta continues to checkout for Ana's car
    Then checkout asks her to verify her licence before she can book
    And once the check is approved she books without leaving checkout
```

## Listing

```gherkin
Feature: Booking mode
  As a host I choose whether renters book my car instantly or send me a request.

  Scenario: A new listing is booked instantly by default
    When Ana starts listing a new car
    Then the listing's booking mode is "instant"

  Scenario: Ana switches the car to booking requests
    Given the car is active and booked instantly
    When Ana sets the car's booking mode to "request" in the car's availability settings
    Then the listing's booking mode is "request"
    And "ListingBookingTermsChanged" is published with booking mode "request"

Feature: Booking terms and car summary reach Booking
  Scenario: Booking learns a newly listed car's terms and summary
    When Ana publishes the car
    Then "CarListed" is published with the daily price, the booking terms and the car summary
    And Booking opens a calendar for the car: booking mode "instant", 1 day notice, trips of 2 to 30 days
    And the calendar's car summary is "VW Golf 2019", Skopje, with the first photo as thumbnail

  Scenario: Changing availability on an active listing reaches Booking
    Given the car is active
    When Ana changes the shortest trip to 3 days
    Then "ListingBookingTermsChanged" is published
    And Booking allows trips of 3 to 30 days for the car

  Scenario: Changing the car's name, first photo or address on an active listing reaches Booking
    Given the car is active
    When Ana replaces the first photo
    Then "ListingSummaryChanged" is published
    And new bookings of the car show the new thumbnail
```

## Booking

```gherkin
Feature: Unavailable days on the car page
  Scenario: Booked and blocked days are greyed out
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    And Ana blocked 2027-03-20 to 2027-03-22
    When anyone opens the car page
    Then 2027-03-10 to 2027-03-12 and 2027-03-20 to 2027-03-21 cannot be picked
    And no renter, booking or reason for the block is shown

  Scenario: Pending requests do not grey out days
    Given the car's booking mode is "request"
    And Vesna's request from 2027-03-05 to 2027-03-08 is pending
    When Bojan opens the car page
    Then 2027-03-05 to 2027-03-07 can still be picked

  Scenario: Back-to-back trips are allowed
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    Then 2027-03-13 can be picked as a pick-up day

Feature: Booking checks the host's terms
  Background:
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    And Ana blocked 2027-03-20 to 2027-03-22

  Scenario Outline: Dates the car's terms do not allow are refused
    When Bojan books the car from <start> to <end>
    Then the booking is refused with "<reason>"

    Examples:
      | start      | end        | reason                                            |
      | 2027-03-01 | 2027-03-04 | the host needs 1 day notice                       |
      | 2027-03-05 | 2027-03-06 | trips with this car last at least 2 days          |
      | 2027-03-05 | 2027-04-20 | trips with this car last at most 30 days          |
      | 2027-03-11 | 2027-03-14 | the car is already booked for some of these dates |
      | 2027-03-19 | 2027-03-21 | the car is not available on some of these dates   |

Feature: Book instantly
  Background:
    Given the car's booking mode is "instant"

  Scenario: Bojan books Ana's car instantly
    When Bojan books the car from 2027-03-05 to 2027-03-08
    Then the car's calendar holds 2027-03-05 to 2027-03-08 for the booking
    And the booking is "confirmed" with a total of 120 EUR (3 days × 40 EUR)
    And the booking keeps the car summary and Bojan's first name
    And "BookingConfirmed" is published, confirmed "instantly"
    And Bojan sees his trip page with "You're booked"

  Scenario: Two renters book the same days at the same moment
    When Bojan and Vesna both book the car from 2027-03-05 to 2027-03-08 at the same time
    Then exactly one booking is confirmed
    And the other renter is told the car is no longer free for those dates

Feature: Request to book
  Background:
    Given the car's booking mode is "request"

  Scenario: Bojan sends a booking request
    When Bojan requests the car from 2027-03-05 to 2027-03-08 at 2027-03-01 10:00
    Then the booking is "requested" with a total of 120 EUR
    And the car's calendar does not hold the dates yet
    And its response deadline is 2027-03-02 10:00
    And "BookingRequested" is published
    And Bojan's trip page says "Request sent. Ana has until 2 Mar, 10:00 to answer."

  Scenario: The response deadline never passes the start of the trip
    Given the car needs 1 hour advance notice
    When Bojan requests the car from 2027-03-02 to 2027-03-04 at 2027-03-01 10:00
    Then its response deadline is 2027-03-02 00:00

  Scenario: Several renters request overlapping dates
    Given Bojan requested the car from 2027-03-05 to 2027-03-08
    And Vesna requested the car from 2027-03-06 to 2027-03-10
    And Marta requested the car from 2027-03-12 to 2027-03-14
    When Ana opens her trip requests
    Then she sees all three requests
    And Bojan's and Vesna's requests are marked "Overlaps with 1 other request"
    And Marta's request is not marked

  Scenario: Accepting one of overlapping requests declines the others
    Given Bojan's request from 2027-03-05 to 2027-03-08 is pending
    And Vesna's request from 2027-03-06 to 2027-03-10 is pending
    And Marta's request from 2027-03-12 to 2027-03-14 is pending
    When Ana accepts Bojan's request
    Then Bojan's booking is "confirmed" and the car's calendar holds 2027-03-05 to 2027-03-08
    And "BookingConfirmed" is published, confirmed "by the host"
    And Vesna's request is declined automatically because the dates are no longer available
    And "BookingDeclined" is published for Vesna's request with reason "dates taken"
    And Marta's request is still pending

  Scenario: A request for days that are already booked is refused
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    When Bojan requests the car from 2027-03-11 to 2027-03-14
    Then the request is refused with "the car is already booked for some of these dates"

  Scenario: Ana declines a request
    Given Bojan's request from 2027-03-05 to 2027-03-08 is pending
    When Ana declines it with the message "The car is at the service that week"
    Then the booking is "declined"
    And "BookingDeclined" is published with reason "declined by host" and Ana's message

  Scenario: Nobody answers in time
    Given Bojan's request has a response deadline of 2027-03-02 10:00
    When the time is 2027-03-02 10:01
    Then the booking is "expired"
    And "BookingRequestExpired" is published

  Scenario: Only the car's host answers a request
    Given Bojan's request is pending
    When another host tries to accept it
    Then it is refused

  Scenario: A request is answered only while it is pending
    Given Bojan's request expired
    When Ana tries to accept it
    Then it is refused with "This request has expired"

Feature: Host calendar
  As a host I see each car's month at a glance and block days when the car is not available.

  Scenario: Ana sees her car's month
    Given the car has a confirmed booking by Bojan from 2027-03-05 to 2027-03-08
    And a trip in progress
    And a pending request by Vesna from 2027-03-20 to 2027-03-22
    And Ana blocked 2027-03-15 to 2027-03-18 with the note "Service"
    When Ana opens the calendar for March 2027
    Then each day shows its daily price
    And Bojan's booking shows as "Confirmed" with his first name and the total
    And the trip in progress shows as "In progress"
    And Vesna's request shows as "Pending" with its response deadline
    And 2027-03-15 to 2027-03-17 show as "Blocked" with the note "Service"

  Scenario: Ana blocks days
    When Ana selects 2027-03-15 to 2027-03-17 and blocks them with the note "Service"
    Then the car's calendar has a block from 2027-03-15 to 2027-03-18
    And "DatesBlocked" is published
    And renters cannot book or request the car on those days
    And search leaves the car out for dates that touch those days

  Scenario: Days with a confirmed booking cannot be blocked
    Given the car has a confirmed booking by Bojan from 2027-03-05 to 2027-03-08
    When Ana tries to block 2027-03-06 to 2027-03-09
    Then it is refused with "Bojan's trip is booked from 5 to 8 Mar"

  Scenario: Blocking days declines the pending requests on them
    Given the car's booking mode is "request"
    And Vesna's request from 2027-03-20 to 2027-03-22 is pending
    When Ana blocks 2027-03-21 to 2027-03-23
    Then Vesna's request is declined automatically because the dates are no longer available

  Scenario: Ana unblocks days
    Given Ana blocked 2027-03-15 to 2027-03-18
    When Ana unblocks that block
    Then renters can book the car on 2027-03-15 to 2027-03-17 again
    And the block is kept in the calendar's history as removed

  Scenario: Past days cannot be blocked
    When Ana tries to block 2027-02-25 to 2027-02-27
    Then it is refused with "You can only block days from today on"

Feature: The trip
  As a renter I start the trip when I pick the car up and end it when I return it.

  Background:
    Given Bojan's booking from 2027-03-05 to 2027-03-08 is confirmed

  Scenario: Bojan starts the trip on the pick-up day
    Given today is 2027-03-05
    When Bojan starts the trip
    Then the booking is "in progress"
    And "TripStarted" is published
    And Bojan's trip page shows "Trip in progress, return on 8 Mar"
    And Ana sees the trip as in progress

  Scenario: A trip cannot start before its pick-up day
    Given today is 2027-03-04
    When Bojan starts the trip
    Then it is refused with "Your trip starts on 5 Mar"

  Scenario: Bojan ends the trip when he returns the car
    Given the trip is in progress
    And today is 2027-03-08
    When Bojan ends the trip
    Then the booking is "completed"
    And "BookingCompleted" is published
    And the trip moves to Bojan's past trips and Ana's trip history

  Scenario: Only the renter starts and ends the trip
    When Ana tries to start Bojan's trip
    Then it is refused

Feature: My trips (renter)
  Scenario: Bojan sees his trips grouped
    Given Bojan has a pending request, a confirmed booking, a trip in progress and a completed trip
    When Bojan opens My trips
    Then "Upcoming" shows the trip in progress first, then the confirmed booking and the pending request
    And "Past" shows the completed trip and any declined or expired requests
    And each trip shows the car's name, thumbnail, city, dates, total and status

Feature: Trips (host)
  Scenario: Ana sees what needs her
    Given Ana has two overlapping pending requests, a booking starting today, a trip in progress and a completed trip
    When Ana opens Trips in the host portal
    Then "Requests" shows both requests with their response deadlines, the overlap mark, and Accept / Decline
    And "Upcoming" shows the booking starting today
    And "In progress" shows the trip in progress
    And "History" shows the completed trip
    And each trip shows the renter's first name, the car, dates and total

  Scenario: Only the renter and the host see a trip
    When another renter opens Bojan's trip
    Then it is refused
```

## Notifications

```gherkin
Feature: Booking emails
  Scenario Outline: Each step of a booking emails the right people
    When "<event>" is published
    Then <recipient> receives the "<template>" email

    Examples:
      | event                              | recipient  | template                       |
      | DriverLicenseVerified              | the renter | driver-license-verified        |
      | LicenseCheckNeedsRetry             | the renter | license-check-retry            |
      | BookingRequested                   | the host   | booking-requested-host         |
      | BookingRequested                   | the renter | booking-requested-renter       |
      | BookingConfirmed (instantly)       | the renter | booking-confirmed-renter       |
      | BookingConfirmed (instantly)       | the host   | booking-confirmed-host         |
      | BookingConfirmed (by the host)     | the renter | booking-accepted-renter        |
      | BookingDeclined (declined by host) | the renter | booking-declined-renter        |
      | BookingDeclined (dates taken)      | the renter | booking-dates-taken-renter     |
      | BookingRequestExpired              | the renter | booking-request-expired-renter |
      | BookingRequestExpired              | the host   | booking-request-expired-host   |
      | TripStarted                        | the host   | trip-started-host              |
      | BookingCompleted                   | the renter | booking-completed              |
      | BookingCompleted                   | the host   | booking-completed-host         |

  Scenario: The host's request email says how long they have
    When "BookingRequested" is published with a response deadline of 2027-03-02 10:00
    Then Ana's email says she has until 2 Mar, 10:00 to accept or decline
    And links to the request in the host portal
```
