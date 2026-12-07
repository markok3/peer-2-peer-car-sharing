#!/usr/bin/env bash
# Seeds demo data for showcasing, using the demo users of the Keycloak realms (docker-compose/keycloak/realms):
#   host   ana.host@example.com / host     -> linked, profile photo, phone, driver's license, payout account,
#                                             agreement accepted, ACTIVE, six published cars
#                                             (Skopje, Ohrid, Bitola) for the home page rows
#   renter bo.renter@example.com / renter  -> linked, driver's license verified by the automatic check
#                                             (the fake ID verification provider: the backend must run with
#                                             LICENSE_VERIFICATION_PROVIDER=fake, the default)
# Tokens come from Keycloak's password grant on the public client carsharing-dev-cli (local development only;
# the web app uses the authorization code flow). Car photos are plain URLs (placeholder images from picsum.photos); the
# host's profile photo goes through the Media module (S3Mock from docker-compose must be running).
# The backend must run with PHONE_VERIFICATION_FIXED_CODE=000000 (or set PHONE_CODE to the code it uses), so that the
# host's mobile number can be confirmed without reading the code from the log.
#
# Usage: ./scripts/seed-demo.sh [api-base-url] [keycloak-url]
#        (defaults http://localhost:8080 and http://localhost:8180/auth). Safe to run again: it adds six more cars.
set -euo pipefail

API="${1:-http://localhost:8080}/api/v1"
KEYCLOAK="${2:-http://localhost:8180/auth}"
JSON='Content-Type: application/json'

id_of() { grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4; }

token() { # realm username password
  curl -sf -X POST "$KEYCLOAK/realms/$1/protocol/openid-connect/token" \
    -d grant_type=password -d client_id=carsharing-dev-cli -d "username=$2" -d "password=$3" \
    | grep -o '"access_token":"[^"]*"' | cut -d'"' -f4
}

HOST_TOKEN=$(token hosts ana.host@example.com host)
RENTER_TOKEN=$(token renters bo.renter@example.com renter)
as_host=(-H "Authorization: Bearer $HOST_TOKEN")
as_renter=(-H "Authorization: Bearer $RENTER_TOKEN")

# Host: first login opens the account (ONBOARDING). Activation needs the host steps of listing a car: profile photo,
# mobile number, driver's license, payout account and the current host agreement.
HOST=$(curl -sf -X PUT "$API/hosts/me" "${as_host[@]}" | id_of)

# Profile photo through Media: upload ticket, PUT the file to storage, completion, wait until processed.
AVATAR="$(mktemp -d)/ana-host.jpg"
curl -sfL "https://picsum.photos/seed/ana-host/600/600.jpg" -o "$AVATAR"
TICKET=$(curl -sf -X POST "$API/media/images" "${as_host[@]}" -H "$JSON" \
  -d '{"access":"PUBLIC","files":[{"contentType":"image/jpeg","sizeBytes":'"$(wc -c < "$AVATAR" | tr -d ' ')"'}]}')
AVATAR_ID=$(echo "$TICKET" | grep -o '"imageId":"[^"]*"' | head -1 | cut -d'"' -f4)
UPLOAD_URL=$(echo "$TICKET" | grep -o '"uploadUrl":"[^"]*"' | head -1 | cut -d'"' -f4)
curl -sf -X PUT "$UPLOAD_URL" -H "Content-Type: image/jpeg" --data-binary @"$AVATAR" > /dev/null
curl -sf -X POST "$API/media/images/$AVATAR_ID/completion" "${as_host[@]}" > /dev/null
for _ in $(seq 30); do
  STATUS=$(curl -sf "$API/media/images/$AVATAR_ID" "${as_host[@]}" | grep -o '"status":"[^"]*"' | cut -d'"' -f4)
  [ "$STATUS" = READY ] && break
  [ "$STATUS" = REJECTED ] && { echo "The profile photo was rejected by Media." >&2; exit 1; }
  sleep 1
done
# Hosts learns about the processed image from an event, asynchronously: retry until it accepts the id.
for _ in $(seq 10); do
  curl -sf -o /dev/null -X PUT "$API/hosts/me/profile-photo" "${as_host[@]}" -H "$JSON" \
    -d '{"imageId":"'"$AVATAR_ID"'"}' && break
  sleep 1
done

# Mobile number: request a code, confirm it (fixed code in local development).
PHONE="+38970123456"
curl -sf -X POST "$API/hosts/me/phone-verification" "${as_host[@]}" -H "$JSON" -d '{"phoneNumber":"'"$PHONE"'"}' > /dev/null
curl -sf -X PUT "$API/hosts/me/phone-number" "${as_host[@]}" -H "$JSON" \
  -d '{"phoneNumber":"'"$PHONE"'","code":"'"${PHONE_CODE:-000000}"'"}' > /dev/null

curl -sf -X PUT "$API/hosts/me/payout-account" "${as_host[@]}" -H "$JSON" \
  -d '{"iban":"DE89370400440532013000","accountHolder":"Ana Host"}' > /dev/null
VERSION=$(curl -sf "$API/hosts/me" "${as_host[@]}" | grep -o '"requiredAgreementVersion":"[^"]*"' | cut -d'"' -f4)
curl -sf -X POST "$API/hosts/me/agreement-acceptance" "${as_host[@]}" -H "$JSON" -d '{"version":"'"$VERSION"'"}' > /dev/null
curl -s -o /dev/null -X POST "$API/hosts/me/activation" "${as_host[@]}"   # 422 when already active: fine

# Renter: first login opens the account; the license is checked automatically. The fake provider's "Approve" button
# is pressed here with curl (409/422 when the license is already verified: fine).
RENTER=$(curl -sf -X PUT "$API/renters/me" "${as_renter[@]}" | id_of)
CHECK=$(curl -s -X POST "$API/renters/me/license-checks" "${as_renter[@]}" -H "$JSON" -d '{}' \
  | grep -o '"checkId":"[^"]*"' | cut -d'"' -f4 || true)
if [ -n "$CHECK" ]; then
  curl -s -o /dev/null -X POST "$API/dev/fake-license-checks/$CHECK/decision" \
    -d "renterId=$RENTER" -d outcome=APPROVED -d returnUrl=http://localhost:3000/account/verification
fi

sleep 2   # Listing learns about the activated host from an event, asynchronously

create_listing() {
  local created id safety
  created=$(curl -sf -X POST "$API/listings" "${as_host[@]}" -H "$JSON" -d "$1")
  id=$(id_of <<< "$created")
  # Publishing needs the current safety and quality standards acknowledged (wizard step SAFETY_STANDARDS).
  safety=$(grep -o '"requiredSafetyStandardsVersion":"[^"]*"' <<< "$created" | cut -d'"' -f4)
  curl -sf -X POST "$API/listings/$id/safety-standards-acknowledgement" "${as_host[@]}" -H "$JSON" \
    -d '{"version":"'"$safety"'"}' > /dev/null
  curl -sf -X POST "$API/listings/$id/publication" "${as_host[@]}" > /dev/null || {
    echo "Publishing listing $id failed" >&2; return 1; }
  echo "$id"
}

L1=$(create_listing '{
  "car": {"make":"Toyota","model":"RAV4","year":2022,"plate":"SK-1234-AB","bodyType":"SUV",
          "transmission":"AUTOMATIC","fuelType":"HYBRID","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","GPS","BLUETOOTH","REVERSING_CAMERA"],
  "rentalTerms": {"minAge":21,"minLicenseYears":2,"dailyMileageLimit":300,"smokingAllowed":false,"petsAllowed":true},
  "location": {"latitude":41.9981,"longitude":21.4254,"address":"Makedonija 1","city":"Skopje"},
  "dailyPrice": {"amount":45,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/rav4-front/1200/800",
                "https://picsum.photos/seed/rav4-side/1200/800",
                "https://picsum.photos/seed/rav4-interior/1200/800"]}')

L2=$(create_listing '{
  "car": {"make":"Volkswagen","model":"Golf","year":2020,"plate":"SK-5678-CD","bodyType":"HATCHBACK",
          "transmission":"MANUAL","fuelType":"DIESEL","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","BLUETOOTH","CRUISE_CONTROL"],
  "rentalTerms": {"minAge":19,"minLicenseYears":1,"dailyMileageLimit":250,"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":42.0045,"longitude":21.4092,"address":"Partizanska 20","city":"Skopje"},
  "dailyPrice": {"amount":28,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/golf-front/1200/800",
                "https://picsum.photos/seed/golf-rear/1200/800"]}')

L3=$(create_listing '{
  "car": {"make":"Tesla","model":"Model 3","year":2023,"plate":"SK-9012-EF","bodyType":"SEDAN",
          "transmission":"AUTOMATIC","fuelType":"ELECTRIC","seats":5,"doors":4},
  "features": ["AIR_CONDITIONING","GPS","BLUETOOTH","HEATED_SEATS","PARKING_SENSORS"],
  "rentalTerms": {"minAge":25,"minLicenseYears":3,"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":41.9930,"longitude":21.4410,"address":"Boulevard Ilinden 5","city":"Skopje"},
  "dailyPrice": {"amount":75,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/model3-front/1200/800",
                "https://picsum.photos/seed/model3-side/1200/800",
                "https://picsum.photos/seed/model3-interior/1200/800",
                "https://picsum.photos/seed/model3-trunk/1200/800"]}')

L4=$(create_listing '{
  "car": {"make":"Hyundai","model":"Ioniq 5","year":2023,"plate":"OH-2468-GH","bodyType":"SUV",
          "transmission":"AUTOMATIC","fuelType":"ELECTRIC","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","GPS","BLUETOOTH","APPLE_CARPLAY","HEATED_SEATS"],
  "rentalTerms": {"minAge":23,"minLicenseYears":2,"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":41.1172,"longitude":20.8016,"address":"Kej Makedonija 10","city":"Ohrid"},
  "dailyPrice": {"amount":82,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/ioniq5-front/1200/800",
                "https://picsum.photos/seed/ioniq5-side/1200/800"]}')

L5=$(create_listing '{
  "car": {"make":"Dacia","model":"Duster","year":2021,"plate":"OH-1357-IJ","bodyType":"SUV",
          "transmission":"MANUAL","fuelType":"DIESEL","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","BLUETOOTH","ROOF_RACK"],
  "rentalTerms": {"minAge":21,"minLicenseYears":1,"dailyMileageLimit":300,"smokingAllowed":false,"petsAllowed":true},
  "location": {"latitude":41.1231,"longitude":20.8089,"address":"Turistichka 25","city":"Ohrid"},
  "dailyPrice": {"amount":33,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/duster-front/1200/800",
                "https://picsum.photos/seed/duster-side/1200/800"]}')

L6=$(create_listing '{
  "car": {"make":"Volkswagen","model":"Touran","year":2020,"plate":"BT-9753-KL","bodyType":"MINIVAN",
          "transmission":"AUTOMATIC","fuelType":"DIESEL","seats":7,"doors":5},
  "features": ["AIR_CONDITIONING","GPS","CHILD_SEAT","ISOFIX","PARKING_SENSORS"],
  "rentalTerms": {"minAge":21,"minLicenseYears":2,"dailyMileageLimit":350,"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":41.0297,"longitude":21.3292,"address":"Shirok Sokak 40","city":"Bitola"},
  "dailyPrice": {"amount":49,"currency":"EUR"},
  "photoUrls": ["https://picsum.photos/seed/touran-front/1200/800",
                "https://picsum.photos/seed/touran-interior/1200/800"]}')

cat <<OUT
Demo data created.
  Host   ana.host@example.com / host     id $HOST
  Renter bo.renter@example.com / renter  id $RENTER
  Listings: $L1 $L2 $L3 $L4 $L5 $L6

Log in at http://localhost:3000 with those users, or call the API with a token:
  TOKEN=\$(curl -s -d grant_type=password -d client_id=carsharing-dev-cli -d username=bo.renter@example.com \\
    -d password=renter $KEYCLOAK/realms/renters/protocol/openid-connect/token | jq -r .access_token)
  curl -H "Authorization: Bearer \$TOKEN" $API/renters/me
  curl "$API/listings/search?latitude=42.0&longitude=21.43&radiusKm=5"
OUT
