#!/usr/bin/env bash
# Twilio setup for text messages and phone codes (docs/notifications/notifications-v1-sms-twilio.md).
# Put TWILIO_ACCOUNT_SID and TWILIO_AUTH_TOKEN in .env.local (next to pom.xml), then run this once. It:
#   - checks the credentials and tells whether the account is a trial or upgraded
#   - finds or creates the Verify service "Car Sharing" (6-digit SMS codes) and writes its SID to .env.local
#   - switches .env.local to the Twilio providers (NOTIFICATIONS_SMS_PROVIDER=twilio, PHONE_VERIFICATION_PROVIDER=twilio)
# Idempotent: safe to run again. Never prints the auth token.
#
# Usage: ./scripts/twilio-setup.sh                      set up
#        ./scripts/twilio-setup.sh --send-code +389...   also text a test code to that (verified) number
#        ./scripts/twilio-setup.sh --off                 back to the log/fake providers (keys stay in .env.local)
#
# Geographic permissions are not touched (Twilio's API can't change them). If Twilio refuses a country (21408, 60605),
# allow it in the Console under Messaging → Settings → Geo permissions or Verify → Settings → Geo permissions.
set -euo pipefail

ENV_FILE="$(cd "$(dirname "$0")/.." && pwd)/.env.local"
SERVICE_NAME="Car Sharing"

[[ -f "$ENV_FILE" ]] || { echo "No .env.local next to pom.xml. Create it with TWILIO_ACCOUNT_SID and TWILIO_AUTH_TOKEN." >&2; exit 1; }

value() { grep -E "^$1=" "$ENV_FILE" | tail -n 1 | cut -d= -f2- | sed -e 's/^ *//' -e 's/ *$//' -e 's/^"//' -e 's/"$//'; }

# Sets KEY=value in .env.local (replaces the line, or appends it).
set_value() {
  local key="$1" new="$2" tmp
  tmp="$(mktemp)"
  if grep -qE "^$key=" "$ENV_FILE"; then
    awk -v k="$key" -v v="$new" 'BEGIN { FS = OFS = "=" } $1 == k { print k "=" v; next } { print }' "$ENV_FILE" > "$tmp"
  else
    cat "$ENV_FILE" > "$tmp"
    printf '%s=%s\n' "$key" "$new" >> "$tmp"
  fi
  cat "$tmp" > "$ENV_FILE"
  rm -f "$tmp"
}

if [[ "${1:-}" == "--off" ]]; then
  set_value NOTIFICATIONS_SMS_PROVIDER log
  set_value PHONE_VERIFICATION_PROVIDER fake
  echo "Switched to the log/fake providers. Restart the backend."
  exit 0
fi

SID="$(value TWILIO_ACCOUNT_SID)"
TOKEN="$(value TWILIO_AUTH_TOKEN)"
[[ "$SID" == AC* ]] || { echo "Set TWILIO_ACCOUNT_SID=AC... in .env.local (Twilio Console home page, Account info)." >&2; exit 1; }
[[ -n "$TOKEN" ]] || { echo "Set TWILIO_AUTH_TOKEN in .env.local (Twilio Console home page, Account info)." >&2; exit 1; }

API="${TWILIO_API_URL:-https://api.twilio.com}"        # overridable only to test against a stand-in
VERIFY="${TWILIO_VERIFY_URL:-https://verify.twilio.com}"
twilio() { curl -sS -u "$SID:$TOKEN" -w '\n%{http_code}' "$@" || true; }
body() { sed '$d' <<< "$1"; }
status() { tail -n 1 <<< "$1"; }
json() { python3 -c 'import json,sys; d=json.load(sys.stdin); print(eval(sys.argv[1], {}, {"d": d}))' "$1"; }

# 1. Credentials and account type.
response="$(twilio "$API/2010-04-01/Accounts/$SID.json")"
if [[ "$(status "$response")" != 200 ]]; then
  if [[ "$(status "$response")" == 000 ]]; then
    echo "Twilio could not be reached. Check the internet connection." >&2
  else
    echo "Twilio refused the credentials (HTTP $(status "$response")). Check TWILIO_ACCOUNT_SID and TWILIO_AUTH_TOKEN." >&2
  fi
  exit 1
fi
type="$(body "$response" | json 'd.get("type")')"
echo "Credentials OK: account \"$(body "$response" | json 'd.get("friendly_name")')\", type $type."
if [[ "$type" == "Trial" ]]; then
  echo "  Note: a trial account only texts verified numbers and only Twilio's own templates, so booking texts"
  echo "  will be refused (logged, not retried). Phone codes through Verify work to verified numbers."
fi

# 2. Verify service: reuse the one in .env.local or the one named "$SERVICE_NAME", otherwise create it.
service_sid="$(value TWILIO_VERIFY_SERVICE_SID)"
if [[ "$service_sid" == VA* ]]; then
  response="$(twilio "$VERIFY/v2/Services/$service_sid")"
  [[ "$(status "$response")" == 200 ]] || service_sid=""
fi
if [[ "$service_sid" != VA* ]]; then
  response="$(twilio "$VERIFY/v2/Services?PageSize=100")"
  service_sid="$(body "$response" | json "next((s['sid'] for s in d.get('services', []) if s.get('friendly_name') == '$SERVICE_NAME'), '')")"
fi
if [[ "$service_sid" != VA* ]]; then
  response="$(twilio -X POST "$VERIFY/v2/Services" \
    --data-urlencode "FriendlyName=$SERVICE_NAME" --data-urlencode "CodeLength=6")"
  if [[ "$(status "$response")" != 201 ]]; then
    echo "Could not create the Verify service (HTTP $(status "$response")): $(body "$response")" >&2
    exit 1
  fi
  service_sid="$(body "$response" | json 'd["sid"]')"
  echo "Created the Verify service \"$SERVICE_NAME\" ($service_sid)."
else
  echo "Using the Verify service $service_sid."
fi

# 3. .env.local: the service and the Twilio providers.
set_value TWILIO_VERIFY_SERVICE_SID "$service_sid"
[[ -n "$(value TWILIO_SMS_FROM)$(value TWILIO_MESSAGING_SERVICE_SID)" ]] || set_value TWILIO_SMS_FROM CarSharing
set_value NOTIFICATIONS_SMS_PROVIDER twilio
set_value PHONE_VERIFICATION_PROVIDER twilio
echo ".env.local now uses Twilio for texts (from $(value TWILIO_SMS_FROM)) and phone codes. Restart the backend."

# 4. Optional: text a test code.
if [[ "${1:-}" == "--send-code" ]]; then
  to="${2:?Give the number, for example +38970123456}"
  response="$(twilio -X POST "$VERIFY/v2/Services/$service_sid/Verifications" \
    --data-urlencode "To=$to" --data-urlencode "Channel=sms" --data-urlencode "Locale=en")"
  if [[ "$(status "$response")" == 201 ]]; then
    echo "Test code sent to $to."
  else
    echo "Twilio did not send the test code (HTTP $(status "$response")): $(body "$response" | json 'd.get("code"), d.get("message")')" >&2
    echo "60605 or 21408: Twilio blocks that country; allow it under Verify → Settings → Geo permissions." >&2
    exit 1
  fi
fi

