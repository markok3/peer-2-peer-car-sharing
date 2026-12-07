# Booking a car, v2: happy-flow scenarios only

Scenarios only, cut down from `booking-happy-flow-v1-bdd-plan.md`. That file still has the research, decisions, events, API and build order.

```gherkin
Background:
  Given host "Ana" is an active host
  And Ana's car "VW Golf 2019" is listed in Skopje at 40 EUR per day
  And the car's availability is: 1 day advance notice, trips of 2 to 30 days
  And renter "Bojan" has a verified driver's license valid until 2030-01-01
  And today is 2027-03-01
```

## Listing

```gherkin
Feature: Booking mode
  As a host I choose whether renters book my car instantly or send me a request,
  so that I keep control while I am new to hosting.

  Scenario: A new listing is booked instantly by default
    When Ana starts listing a new car
    Then the listing's booking mode is "instant"

  Scenario: The host switches a car to booking requests
    Given Ana's car is booked instantly
    When Ana sets the car's availability with booking mode "request"
    Then the listing's booking mode is "request"
    And "ListingBookingTermsChanged" is published with booking mode "request"

  Scenario: Booking learns a newly listed car's booking terms and summary
    When Ana publishes the car
    Then "CarListed" is published with the daily price, the booking terms and the car summary
    And Booking opens a car calendar with booking mode "instant", 1 day advance notice, trips of 2 to 30 days
    And the calendar's car summary is "VW Golf 2019", Skopje, with the first photo as thumbnail

  Scenario: Changing availability on an active listing reaches Booking
    Given the car is active
    When Ana changes the shortest trip to 3 days
    Then "ListingBookingTermsChanged" is published
    And Booking's calendar for the car allows trips of 3 to 30 days

  Scenario: Changing the car's name, photos or address on an active listing reaches Booking
    Given the car is active
    When Ana replaces the first photo
    Then "ListingSummaryChanged" is published
    And Booking's car summary shows the new thumbnail for future bookings
```

## Renters

```gherkin
Feature: Renter eligible to book
  Scenario: A renter becomes eligible once staff verify their licence
    Given Bojan submitted his driver's license
    When staff verify it, valid until 2030-01-01
    Then "DriverLicenseVerified" is published
    And Booking records that Bojan may rent until 2030-01-01
```

## Booking

```gherkin
Feature: The car's calendar on the car page
  As a renter I see which days are already taken, so that I pick dates that work.

  Scenario: Booked and requested days are greyed out
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    And a pending request from 2027-03-20 to 2027-03-22
    When anyone opens the car page for March and April 2027
    Then the days 2027-03-10 to 2027-03-12 and 2027-03-20 to 2027-03-21 are unavailable
    And no renter or booking is revealed

  Scenario: Back-to-back trips are allowed
    Given the car has a confirmed booking from 2027-03-10 to 2027-03-13
    Then 2027-03-13 is available as a pick-up day
```

```gherkin
Feature: Trip quote
  As a renter I see the price of my trip and how it will be confirmed before I book.

  Scenario: Quote for available dates on an instant car
    When Bojan asks for a quote from 2027-03-05 to 2027-03-08
    Then the quote is 3 days × 40 EUR = 120 EUR
    And the booking mode is "instant"
    And the button reads "Book instantly"

  Scenario: Quote on a request car
    Given the car's booking mode is "request"
    When Bojan asks for a quote from 2027-03-05 to 2027-03-08
    Then the booking mode is "request"
    And the button reads "Request to book"
    And the page says the host answers within 24 hours

  Scenario Outline: Dates the host's terms do not allow are refused
    When Bojan asks for a quote from <start> to <end>
    Then the quote is refused with "<reason>"

    Examples:
      | start      | end        | reason                                        |
      | 2027-03-01 | 2027-03-04 | the host needs 1 day notice                   |
      | 2027-03-05 | 2027-03-06 | trips with this car last at least 2 days      |
      | 2027-03-05 | 2027-04-20 | trips with this car last at most 30 days      |
      | 2027-03-11 | 2027-03-14 | the car is already booked for some of these dates |
```

```gherkin
Feature: Book instantly
  As a renter I book a car that is booked instantly and my trip is confirmed at once.

  Scenario: Bojan books Ana's car instantly
    Given the car's booking mode is "instant"
    When Bojan books the car from 2027-03-05 to 2027-03-08
    Then the car's calendar holds 2027-03-05 to 2027-03-08 for the booking
    And the booking is "confirmed" with a total of 120 EUR
    And the booking keeps the car summary and Bojan's first name
    And "BookingConfirmed" is published, confirmed "instantly"
    And Bojan is taken to the trip page, which says "You're booked"

  Scenario: Two renters try to book the same days at the same moment
    Given Bojan and Vesna both book the car from 2027-03-05 to 2027-03-08 at the same time
    Then exactly one booking is confirmed
    And the other renter is told the car is no longer free for those dates
```

```gherkin
Feature: Request to book
  As a renter I ask to book a car whose host confirms each trip.
  As a host I accept or decline each request.

  Background:
    Given the car's booking mode is "request"

  Scenario: Bojan sends a booking request
    When Bojan requests the car from 2027-03-05 to 2027-03-08 at 2027-03-01 10:00
    Then the car's calendar holds 2027-03-05 to 2027-03-08 for the booking
    And the booking is "requested" with a total of 120 EUR
    And its response deadline is 2027-03-02 10:00
    And "BookingRequested" is published
    And Bojan's trip page says "Request sent. Ana has until 2 Mar, 10:00 to answer."

  Scenario: The response deadline never passes the start of the trip
    Given the car needs 1 hour advance notice
    When Bojan requests the car from 2027-03-02 to 2027-03-04 at 2027-03-01 10:00
    Then its response deadline is 2027-03-02 00:00

  Scenario: Ana accepts the request
    Given Bojan's request from 2027-03-05 to 2027-03-08 is pending
    When Ana accepts it
    Then the booking is "confirmed"
    And the dates stay held on the car's calendar
    And "BookingConfirmed" is published, confirmed "by the host"

  Scenario: Ana declines the request
    Given Bojan's request from 2027-03-05 to 2027-03-08 is pending
    When Ana declines it with the message "The car is at the service that week"
    Then the booking is "declined"
    And "BookingDeclined" is published with Ana's message
    And the car's calendar releases 2027-03-05 to 2027-03-08
    And other renters can book those days again

  Scenario: Nobody answers in time
    Given Bojan's request has a response deadline of 2027-03-02 10:00
    When the time is 2027-03-02 10:01
    Then the booking is "expired"
    And "BookingRequestExpired" is published
    And the car's calendar releases its dates

  Scenario: Only the car's host answers a request
    Given Bojan's request is pending
    When another host tries to accept it
    Then it is refused

  Scenario: A request can be answered only while it is pending
    Given Bojan's request expired
    When Ana tries to accept it
    Then it is refused with "This request has expired"
```

```gherkin
Feature: The trip
  As a host I mark when I hand the car over and when I get it back,
  so that both of us see where the trip stands.

  Background:
    Given Bojan's booking from 2027-03-05 to 2027-03-08 is confirmed

  Scenario: Ana starts the trip on the pick-up day
    Given today is 2027-03-05
    When Ana starts the trip
    Then the booking is "in progress"
    And "TripStarted" is published
    And Bojan's trip page shows "Trip in progress, return on 8 Mar"

  Scenario: A trip cannot start before its pick-up day
    Given today is 2027-03-04
    When Ana starts the trip
    Then it is refused with "The trip starts on 5 Mar"

  Scenario: Ana ends the trip when the car is back
    Given the trip is in progress
    And today is 2027-03-08
    When Ana ends the trip
    Then the booking is "completed"
    And "BookingCompleted" is published
    And the trip moves to Bojan's past trips and Ana's completed trips

  Scenario: Only the host starts and ends the trip
    When Bojan tries to start the trip
    Then it is refused
```

```gherkin
Feature: My trips (renter)
  Scenario: Bojan sees his trips grouped
    Given Bojan has a pending request, a confirmed booking, a trip in progress and a completed trip
    When Bojan opens My trips
    Then "Upcoming" shows the trip in progress first, then the confirmed booking and the pending request
    And "Past" shows the completed trip and any declined or expired requests
    And each trip shows the car's name, thumbnail, city, dates, total and status

Feature: Trips (host)
  Scenario: Ana sees what needs her
    Given Ana has a pending request, a booking starting today, a trip in progress and a completed trip
    When Ana opens Trips in the host portal
    Then "Requests" shows the pending request with its response deadline and Accept / Decline
    And "Upcoming" shows the booking starting today with "Start trip"
    And "In progress" shows the trip with "End trip"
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
      | event                                   | recipient | template                     |
      | BookingRequested                        | the host  | booking-requested-host       |
      | BookingRequested                        | the renter| booking-requested-renter     |
      | BookingConfirmed (instantly)            | the renter| booking-confirmed-renter     |
      | BookingConfirmed (instantly)            | the host  | booking-confirmed-host       |
      | BookingConfirmed (by the host)          | the renter| booking-accepted-renter      |
      | BookingDeclined                         | the renter| booking-declined-renter      |
      | BookingRequestExpired                   | the renter| booking-request-expired-renter |
      | BookingRequestExpired                   | the host  | booking-request-expired-host |
      | TripStarted                             | the renter| trip-started-renter          |
      | BookingCompleted                        | the renter| booking-completed (exists)   |
      | BookingCompleted                        | the host  | booking-completed-host       |

  Scenario: The host's request email says how long they have
    When "BookingRequested" is published with a response deadline of 2027-03-02 10:00
    Then Ana's email says she has until 2 Mar, 10:00 to accept or decline
    And links to the request in the host portal
```
