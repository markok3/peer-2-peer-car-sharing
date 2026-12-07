# Notifications v1: text messages (SMS) and phone verification with Twilio

Status: built on `feature/sms-twilio`. Keep later iterations as new `-v2-...` files.

## 1. What was asked

"Add phone integration in the notification service using Twilio, with interfaces so the logic is easily separated."
The Notifications module sends text messages and verifies phone numbers; Twilio is one provider behind ports and
can be swapped without touching listeners, services or other modules.

## 2. Design

```
Booking events ─▶ BookingTextMessagesListener ─▶ INotificationService.text(kind, id, SmsTemplate, model)
                                                    │  IRecipientDirectory (HostContacts: verified number, texts on?)
                                                    │  ISmsTemplateRenderer (resources/notifications/sms/*.txt)
                                                    ▼
                                               ISmsProvider ── LoggingSmsProvider (log, default)
                                                            └─ TwilioSmsProvider (twilio)

Hosts ─▶ hosts.HostPhoneVerifier (Hosts' own port) ─▶ HostPhoneVerifierAdapter ─▶ IPhoneVerification
                                                                                   ├─ FakePhoneVerification (fake, default)
                                                                                   └─ TwilioVerifyPhoneVerification (twilio)
```

- **Ports.** `application.provider.ISmsProvider` (send one rendered text) and the public `IPhoneVerification`
  (send a code, check a code). Adapters are chosen by configuration: `app.notifications.sms.provider`
  (`log` | `twilio`) and `app.notifications.phone-verification.provider` (`fake` | `twilio`). Only
  `notifications.infrastructure.twilio` knows Twilio (plain REST with Spring's `RestClient`, no Twilio SDK).
- **The fixed-code switch is gone.** Hosts' `app.hosts.phone-verification-required` flag and
  `HostAccount.changePhoneNumber` were removed: a mobile number is always confirmed with a code. Locally the `fake`
  provider writes the code to the log and, by default in `application.yml`, every code is `000000`
  (`PHONE_VERIFICATION_FIXED_CODE`, empty = random codes).
- **Errors.** Only Twilio's 400 answers are permanent (it refuses the number or message and will again); 401/403
  (wrong credentials), 429, 5xx and network errors are transient, so texts wait until the setup is fixed. For booking texts a
  transient failure is rethrown, so the event publication registry retries that one text; a permanent one is logged
  and dropped (same as emails). For phone codes `HostPhoneVerifierAdapter` turns a refused number into a
  `phoneNumber` field error (422), an unreachable provider into 503 (`shared.domain.ServiceUnavailableException`),
  and Twilio's "too many attempts" (60202, 60203) into 429 with `Retry-After`.
- **Who gets texts.** Hosts, on their verified mobile number, when `HostAccount.smsPreferences.tripUpdates` is on
  (default on; Settings → Notifications → Text messages, `PUT /api/v1/hosts/me/sms-preferences`).
  `HostContact` carries `mobileNumber` and `tripUpdateTexts`, so Notifications stays stateless and
  `Recipient.numberForTripTexts()` decides. Renters have no mobile number yet: they get emails only.
- **Which texts** (`SmsTemplate`, all trip updates, plain ASCII so one part holds 160 characters):

  | Event | Text to the host |
  |---|---|
  | `BookingRequested` | "{renter} wants to book your {car}, {dates}. Answer by {deadline}: {link}" |
  | `BookingConfirmed` (instant only) | "your {car} was booked for {dates}. {link}" |
  | `BookingCancelled` (by the renter) | "the renter cancelled the trip in your {car}, {dates}. The days are free again." |
  | `PickUpReminderIssued` | "your {car} is picked up tomorrow. Have it clean and fuelled. {link}" |
  | `ReturnReminderIssued` | "your {car} comes back tomorrow. {link}" |

- **Trip reminders are Booking's decision.** `TripReminderJob` (every 15 minutes, from
  `app.booking.trip-reminder-hour`, default 10:00 in `app.booking.zone`, so nobody gets a text at night) calls
  `Booking.remindOfPickUp` / `remindOfReturn` per booking in its own transaction. The aggregate reminds once
  (`pick_up_reminded_at`, `return_reminded_at`) and publishes `PickUpReminderIssued` / `ReturnReminderIssued`.
  Notifications texts the host and emails the renter (`PICK_UP_REMINDER_RENTER`, `RETURN_REMINDER_RENTER`).
- **Migrations** `V60__hosts_sms_preferences.sql`, `V61__booking_trip_reminders.sql`. Notifications/SMS work uses
  V60-V69 (`spring.flyway.out-of-order: true`, like payments' V40-V49).

## 3. Twilio and North Macedonia (checked December 2026)

- The **free trial is not available** for sign-ups from North Macedonia (it is offered in selected countries only,
  and SMS on a trial is limited to the sign-up country). Trial texts can also only use Twilio's canned templates, so
  our own booking texts can't be sent on a trial anywhere. Testing with real texts needs an **upgraded
  (pay-as-you-go) account**. Sources: https://www.twilio.com/docs/usage/trials and
  https://www.twilio.com/docs/usage/trials/try-out-sms
- **Sender.** North Macedonia accepts an **alphanumeric sender ID** without registration (for example
  `CarSharing`, up to 11 characters; avoid generic ones like `SMS` or `INFO`). Twilio long numbers are delivered
  best effort with the sender replaced. Two-way SMS is not supported, so a renter can't text back.
  Source: https://www.twilio.com/en-us/guidelines/mk/sms
- **Cost.** About **$0.20 per SMS part** to North Macedonia (November 2026 price list,
  https://www.twilio.com/en-us/sms/pricing/mk). A part is 160 plain characters; a text with a link is usually two.
  A Verify code costs about $0.05 per successful verification plus the SMS.
- **Compliance.** Text only with consent (the host verifies their own number and can turn texts off), during the
  day (the reminder hour), and support STOP (Twilio handles STOP/HELP on its numbers; error 21610 = unsubscribed).

## 4. Setting it up

Locally nothing is needed: texts and codes go to the log, every code is `000000`.

To send real texts:

1. Create a Twilio account at https://www.twilio.com/try-twilio and upgrade it (Console → Upgrade, add a card;
   pay-as-you-go).
2. **Messaging → Settings → Geo permissions**: tick North Macedonia (and any other country you'll text).
3. **Verify → Services → Create new**: name it "Car Sharing", channel SMS, code length 6. Copy its **Service SID**
   (`VA...`). Under **Verify → Settings → Geo permissions** tick North Macedonia too.
4. **Account info** on the Console home page: copy the **Account SID** (`AC...`) and the **Auth token**.
5. Put them in `.env.local` next to `pom.xml` (ignored by Git; never commit or paste them anywhere):

   ```properties
   NOTIFICATIONS_SMS_PROVIDER=twilio
   PHONE_VERIFICATION_PROVIDER=twilio
   TWILIO_ACCOUNT_SID=AC...
   TWILIO_AUTH_TOKEN=...
   TWILIO_VERIFY_SERVICE_SID=VA...
   TWILIO_SMS_FROM=CarSharing
   ```

   The two providers are independent: you can text with Twilio and keep the fake codes, or the other way round.
6. Restart the backend. The log says "Text messages are sent by Twilio from CarSharing" and "Phone numbers are
   verified with Twilio Verify". A missing setting stops the start with a message naming it.
7. Check it: as a host, Settings → Phone (or the listing wizard's mobile number step), enter your number, type the
   code you get. Then book one of your cars as a renter: the host number gets "... wants to book your ...".

Errors to look for in the log: 21408 (country not allowed in Geo permissions), 21211 (invalid number),
21612/21614 (number can't receive SMS, landline), 21610 (the number sent STOP), 20003 (wrong SID or token),
60200 (Verify: invalid number), 60605 (Verify geo permissions).

## 5. Not built

- Renters' mobile numbers (and so texts to renters). Same port and templates; Renters would need its own
  `RenterPhoneVerifier` port like Hosts and a number on `RenterAccount`.
- Delivery receipts (Twilio status callbacks), WhatsApp, voice codes.
