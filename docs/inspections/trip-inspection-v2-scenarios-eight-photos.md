# Trip inspection, v2: check-in and check-out scenarios, eight photos

Scenarios only. Change since v1 (`trip-inspection-v1-scenarios.md`): Marko chose photos only, no interior video,
and eight required photos: the four sides, the front seats, the back seats, the trunk and the dashboard (v1 had seven,
without the trunk). Everything else is unchanged. Before the renter starts a trip (pick-up) and again before ending it (return), they
walk through a guided inspection of the car. The trip can only start or end once that inspection is complete. The
photos are the shared record of the car's condition for the renter and the host.

Decisions in this version:

- **Own bounded context, `inspections` ("Trip inspections").** An inspection speaks its own language (exterior sides,
  interior, dashboard, odometer, fuel level, damage report) and will grow into damage claims; Booking only needs to
  know "is the check-in (check-out) inspection done?". Own schema `inspections`, own events, depends on Booking (not
  the other way round), so it can become its own service.
- **Booking asks, Inspections answers (one hop).** Booking owns the port `booking.TripInspections` and asks it when
  the renter starts or ends the trip; Inspections implements it from its own table. When an inspection is opened,
  Inspections asks Booking's open host service `booking.Trips` for the trip's renter, host, dates and status (a live
  answer: a trip must be confirmed, or under way, right now). No module cycle: only Inspections depends on Booking.
- **Photos are Media images.** Uploaded as public images (unguessable permanent URLs, the same as listing photos) so
  the host can see them too; Inspections keeps a local copy of the renter's processed images from `ImageProcessed`
  and checks that a renter attaches only their own photos. Only the trip's renter and host get them through the API.
- **Eight photos, no video.** Front, left side, back, right side, front seats, back seats, trunk, dashboard. Damage
  photos come on top of these.

```gherkin
Background:
  Given host "Ana" lists her "VW Golf 2019" in Skopje
  And renter "Bojan" has a confirmed trip in Ana's car from 2027-03-10 to 2027-03-13
```

## Check-in (pick-up)

```gherkin
Feature: Check-in inspection before the trip starts
  As a renter I photograph the car before I drive away, so that nobody blames me for damage that was already there.
  As a host I see the car's condition at pick-up.

  Scenario: Bojan cannot start the trip without the check-in
    Given today is 2027-03-10
    When Bojan tries to start the trip
    Then he is told to finish the check-in inspection first
    And the trip is still confirmed

  Scenario: The check-in opens on the pick-up day
    Given today is 2027-03-09
    When Bojan opens the check-in inspection
    Then he is told he can check in from 2027-03-10, the pick-up day

  Scenario: Only the renter checks the car in
    Given today is 2027-03-10
    When Ana opens the check-in inspection of Bojan's trip
    Then she is not allowed to

  Scenario: Bojan is shown how to photograph the car
    Given today is 2027-03-10
    When Bojan starts the check-in
    Then he sees an illustration of the car with the four sides to photograph, one at a time
    And tips: step back to fit the whole side, good light, photograph every side in landscape

  Scenario: Exterior photos from all four sides
    When Bojan photographs the front, the left side, the back and the right side
    Then each photo is kept for its side
    And a side can be taken again, replacing the earlier photo

  Scenario: Three photos of the inside
    When Bojan photographs the front seats, the back seats and the open trunk
    Then the three inside photos are kept

  Scenario: Dashboard with fuel level and mileage
    When Bojan photographs the dashboard
    And enters the odometer reading 84,210 km and the fuel level 3/4
    Then the reading is kept with the photo

  Scenario: Reporting existing damage
    When Bojan reports damage with 2 photos and the note "Scratch on the rear bumper"
    Then the damage report is kept with its photos and note

  Scenario: Damage needs a photo, the note is optional
    When Bojan reports damage with no photo
    Then he is asked to add at least one photo of the damage

  Scenario: No damage
    When Bojan says he found no damage
    Then the damage step is done without photos

  Scenario: The check-in is resumed where it was left
    Given Bojan took the four exterior photos and closed the app
    When he opens the check-in again
    Then the four photos are still there and he continues with the inside

  Scenario: Finishing the check-in starts the trip
    Given Bojan has taken all eight photos (four sides, front seats, back seats, trunk, dashboard)
    And he has entered the dashboard readings and answered the damage step
    When he finishes the check-in and starts the trip
    Then the check-in is complete and can no longer be changed
    And "TripInspectionCompleted" is published for the check-in
    And the trip is under way

  Scenario: An unfinished check-in cannot be completed
    Given Bojan has not photographed the back and the dashboard
    When he tries to finish the check-in
    Then he is told what is missing: the back, the dashboard

  Scenario: Only the renter's own photos
    When Bojan attaches a photo another account uploaded
    Then it is refused

  Scenario: Ana sees the check-in
    Given Bojan completed the check-in
    When Ana opens the trip
    Then she sees the photos, the odometer reading, the fuel level and any damage Bojan reported
```

## Check-out (return)

```gherkin
Feature: Check-out inspection before the trip ends
  The same steps again when the car comes back.

  Background:
    Given Bojan completed the check-in with the odometer at 84,210 km
    And the trip is under way

  Scenario: Bojan cannot end the trip without the check-out
    Given today is 2027-03-13
    When Bojan tries to end the trip
    Then he is told to finish the check-out inspection first

  Scenario: The check-out opens on the return day
    Given today is 2027-03-12
    When Bojan opens the check-out inspection
    Then he is told he can check out from 2027-03-13, the return day

  Scenario: The odometer cannot go backwards
    Given today is 2027-03-13
    When Bojan enters the odometer reading 84,100 km at check-out
    Then he is told the reading must be at least 84,210 km, the reading at pick-up

  Scenario: Finishing the check-out ends the trip
    Given Bojan has done every step of the check-out with the odometer at 84,630 km and the fuel level full
    When he finishes the check-out and ends the trip
    Then the check-out is complete
    And "TripInspectionCompleted" is published for the check-out
    And the trip is completed

  Scenario: Trips started before inspections existed
    Given a trip was started before check-ins existed
    When its renter checks out on the return day
    Then the check-out works without a check-in to compare with
```
