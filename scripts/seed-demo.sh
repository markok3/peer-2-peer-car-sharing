#!/usr/bin/env bash
# Seeds demo data for showcasing, using the demo users of the Keycloak realms (deploy/compose/keycloak/realms):
#   host   ana.host@example.com / host-demo-pass -> linked, profile photo, phone, driver's license, payout account,
#                                             agreement accepted, ACTIVE, six published cars
#                                             (Skopje, Ohrid, Bitola) for the home page rows
#   renter bo.renter@example.com / renter-demo-pass -> linked, driver's license verified by the automatic check
#                                             (the fake ID verification provider: the backend must run with
#                                             LICENSE_VERIFICATION_PROVIDER=fake, the default)
# Tokens come from Keycloak's password grant on the public client carsharing-dev-cli (local development only;
# the web app uses the authorization code flow). All photos (the host's profile photo and the car photos) are placeholder
# images downloaded from picsum.photos and uploaded through the Media module (S3Mock from deploy/compose must be running).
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

HOST_TOKEN=$(token hosts ana.host@example.com host-demo-pass)
RENTER_TOKEN=$(token renters bo.renter@example.com renter-demo-pass)
as_host=(-H "Authorization: Bearer $HOST_TOKEN")
as_renter=(-H "Authorization: Bearer $RENTER_TOKEN")

# Host: first login opens the account (ONBOARDING). Activation needs the host steps of listing a car: profile photo,
# mobile number, driver's license, payout account and the current host agreement.
HOST=$(curl -sf -X PUT "$API/hosts/me" "${as_host[@]}" | id_of)

# Uploads one picsum.photos image through Media as the host (ticket, PUT to storage, completion) and waits until Media
# has processed it. Prints the image id.
PHOTOS_DIR="$(mktemp -d)"
upload_photo() { # picsum-seed width height
  local file="$PHOTOS_DIR/$1.jpg" ticket image_id upload_url status
  curl -sfL "https://picsum.photos/seed/$1/$2/$3.jpg" -o "$file"
  ticket=$(curl -sf -X POST "$API/media/images" "${as_host[@]}" -H "$JSON" \
    -d '{"access":"PUBLIC","files":[{"contentType":"image/jpeg","sizeBytes":'"$(wc -c < "$file" | tr -d ' ')"'}]}')
  image_id=$(echo "$ticket" | grep -o '"imageId":"[^"]*"' | head -1 | cut -d'"' -f4)
  upload_url=$(echo "$ticket" | grep -o '"uploadUrl":"[^"]*"' | head -1 | cut -d'"' -f4)
  curl -sf -X PUT "$upload_url" -H "Content-Type: image/jpeg" --data-binary @"$file" > /dev/null
  curl -sf -X POST "$API/media/images/$image_id/completion" "${as_host[@]}" > /dev/null
  for _ in $(seq 30); do
    status=$(curl -sf "$API/media/images/$image_id" "${as_host[@]}" | grep -o '"status":"[^"]*"' | cut -d'"' -f4)
    [ "$status" = READY ] && { echo "$image_id"; return 0; }
    [ "$status" = REJECTED ] && { echo "Media rejected the image $1." >&2; return 1; }
    sleep 1
  done
  echo "Media did not process the image $1 in time." >&2
  return 1
}

# Profile photo through Media.
AVATAR_ID=$(upload_photo ana-host 600 600)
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

# Payout account (Balances): opened at the payout provider, then read back. With the fake provider it is ready at
# once; with Stripe the host finishes Stripe's onboarding in Settings -> Payouts first.
curl -sf -X PUT "$API/balances/me/payout-account" "${as_host[@]}" > /dev/null
curl -sf -X POST "$API/balances/me/payout-account/refresh" "${as_host[@]}" > /dev/null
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

# Uploads the car's photos through Media (picsum seeds after the listing JSON), creates the listing with their ids,
# acknowledges the safety standards and publishes it. Listing learns that the photos are processed from Media's
# ImageProcessed event, asynchronously, and only processed photos can go live: publishing is retried until it has.
create_listing() { # listing-json photo-seed...
  local listing="$1" created id safety photo_ids="" seed
  shift
  for seed in "$@"; do
    photo_ids+="${photo_ids:+,}\"$(upload_photo "$seed" 1200 800)\""
  done
  created=$(curl -sf -X POST "$API/listings" "${as_host[@]}" -H "$JSON" -d "${listing%\}}, \"photoIds\": [$photo_ids]}")
  id=$(id_of <<< "$created")
  # Publishing needs the current safety and quality standards acknowledged (wizard step SAFETY_STANDARDS).
  safety=$(grep -o '"requiredSafetyStandardsVersion":"[^"]*"' <<< "$created" | cut -d'"' -f4)
  curl -sf -X POST "$API/listings/$id/safety-standards-acknowledgement" "${as_host[@]}" -H "$JSON" \
    -d '{"version":"'"$safety"'"}' > /dev/null
  for _ in $(seq 15); do
    curl -sf -o /dev/null -X POST "$API/listings/$id/publication" "${as_host[@]}" && { echo "$id"; return 0; }
    sleep 1
  done
  echo "Publishing listing $id failed" >&2
  return 1
}

L1=$(create_listing '{
  "car": {"make":"Toyota","model":"RAV4","year":2022,"plate":"SK-1234-AB","bodyType":"SUV",
          "transmission":"AUTOMATIC","fuelType":"HYBRID","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","GPS","BLUETOOTH","REVERSING_CAMERA"],
  "rentalTerms": {"minAge":21,"minLicenseYears":2,"dailyMileageLimit":300,"extraKmFee":{"amount":0.25,"currency":"EUR"},"smokingAllowed":false,"petsAllowed":true},
  "location": {"latitude":41.9981,"longitude":21.4254,"address":"Makedonija 1","city":"Skopje"},
  "dailyPrice": {"amount":45,"currency":"EUR"}}' \
  rav4-front rav4-side rav4-interior)

L2=$(create_listing '{
  "car": {"make":"Volkswagen","model":"Golf","year":2020,"plate":"SK-5678-CD","bodyType":"HATCHBACK",
          "transmission":"MANUAL","fuelType":"DIESEL","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","BLUETOOTH","CRUISE_CONTROL"],
  "rentalTerms": {"minAge":19,"minLicenseYears":1,"dailyMileageLimit":250,"extraKmFee":{"amount":0.25,"currency":"EUR"},"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":42.0045,"longitude":21.4092,"address":"Partizanska 20","city":"Skopje"},
  "dailyPrice": {"amount":28,"currency":"EUR"}}' \
  golf-front golf-rear)

L3=$(create_listing '{
  "car": {"make":"Tesla","model":"Model 3","year":2023,"plate":"SK-9012-EF","bodyType":"SEDAN",
          "transmission":"AUTOMATIC","fuelType":"ELECTRIC","seats":5,"doors":4},
  "features": ["AIR_CONDITIONING","GPS","BLUETOOTH","HEATED_SEATS","PARKING_SENSORS"],
  "rentalTerms": {"minAge":25,"minLicenseYears":3,"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":41.9930,"longitude":21.4410,"address":"Boulevard Ilinden 5","city":"Skopje"},
  "dailyPrice": {"amount":75,"currency":"EUR"}}' \
  model3-front model3-side model3-interior model3-trunk)

L4=$(create_listing '{
  "car": {"make":"Hyundai","model":"Ioniq 5","year":2023,"plate":"OH-2468-GH","bodyType":"SUV",
          "transmission":"AUTOMATIC","fuelType":"ELECTRIC","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","GPS","BLUETOOTH","APPLE_CARPLAY","HEATED_SEATS"],
  "rentalTerms": {"minAge":23,"minLicenseYears":2,"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":41.1172,"longitude":20.8016,"address":"Kej Makedonija 10","city":"Ohrid"},
  "dailyPrice": {"amount":82,"currency":"EUR"}}' \
  ioniq5-front ioniq5-side)

L5=$(create_listing '{
  "car": {"make":"Dacia","model":"Duster","year":2021,"plate":"OH-1357-IJ","bodyType":"SUV",
          "transmission":"MANUAL","fuelType":"DIESEL","seats":5,"doors":5},
  "features": ["AIR_CONDITIONING","BLUETOOTH","ROOF_RACK"],
  "rentalTerms": {"minAge":21,"minLicenseYears":1,"dailyMileageLimit":300,"extraKmFee":{"amount":0.25,"currency":"EUR"},"smokingAllowed":false,"petsAllowed":true},
  "location": {"latitude":41.1231,"longitude":20.8089,"address":"Turistichka 25","city":"Ohrid"},
  "dailyPrice": {"amount":33,"currency":"EUR"}}' \
  duster-front duster-side)

L6=$(create_listing '{
  "car": {"make":"Volkswagen","model":"Touran","year":2020,"plate":"BT-9753-KL","bodyType":"MINIVAN",
          "transmission":"AUTOMATIC","fuelType":"DIESEL","seats":7,"doors":5},
  "features": ["AIR_CONDITIONING","GPS","CHILD_SEAT","ISOFIX","PARKING_SENSORS"],
  "rentalTerms": {"minAge":21,"minLicenseYears":2,"dailyMileageLimit":350,"extraKmFee":{"amount":0.25,"currency":"EUR"},"smokingAllowed":false,"petsAllowed":false},
  "location": {"latitude":41.0297,"longitude":21.3292,"address":"Shirok Sokak 40","city":"Bitola"},
  "dailyPrice": {"amount":49,"currency":"EUR"}}' \
  touran-front touran-interior)

cat <<OUT
Demo data created.
  Host   ana.host@example.com / host-demo-pass id $HOST
  Renter bo.renter@example.com / renter-demo-pass id $RENTER
  Listings: $L1 $L2 $L3 $L4 $L5 $L6

Log in at http://localhost:3000 with those users, or call the API with a token:
  TOKEN=\$(curl -s -d grant_type=password -d client_id=carsharing-dev-cli -d username=bo.renter@example.com \\
    -d password=renter-demo-pass $KEYCLOAK/realms/renters/protocol/openid-connect/token | jq -r .access_token)
  curl -H "Authorization: Bearer \$TOKEN" $API/renters/me
  curl "$API/listings/search?latitude=42.0&longitude=21.43&radiusKm=5"
OUT
