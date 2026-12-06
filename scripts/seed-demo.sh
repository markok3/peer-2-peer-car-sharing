#!/usr/bin/env bash
# Seeds demo data for showcasing, using the demo users of the Keycloak realms (docker-compose/keycloak/realms):
#   host   ana.host@example.com / host     -> linked, payout account, agreement accepted, ACTIVE, three published cars
#   renter bo.renter@example.com / renter  -> linked, driver's license submitted and verified by staff
#   staff  admin@example.com / admin      -> verifies the license
# Tokens come from Keycloak's password grant on the public client carsharing-dev-cli (local development only;
# the web app uses the authorization code flow). Photos are plain URLs (placeholder images from picsum.photos).
#
# Usage: ./scripts/seed-demo.sh [api-base-url] [keycloak-url]
#        (defaults http://localhost:8080 and http://localhost:8180/auth). Safe to run again: it adds three more cars.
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
STAFF_TOKEN=$(token staff admin@example.com admin)
as_host=(-H "Authorization: Bearer $HOST_TOKEN")
as_renter=(-H "Authorization: Bearer $RENTER_TOKEN")
as_staff=(-H "Authorization: Bearer $STAFF_TOKEN")

# Host: first login opens the account (ONBOARDING); payout account + current agreement, then activation.
HOST=$(curl -sf -X PUT "$API/hosts/me" "${as_host[@]}" | id_of)
curl -sf -X PUT "$API/hosts/me/payout-account" "${as_host[@]}" -H "$JSON" \
  -d '{"iban":"DE89370400440532013000","accountHolder":"Ana Host"}' > /dev/null
VERSION=$(curl -sf "$API/hosts/me" "${as_host[@]}" | grep -o '"requiredAgreementVersion":"[^"]*"' | cut -d'"' -f4)
curl -sf -X POST "$API/hosts/me/agreement-acceptance" "${as_host[@]}" -H "$JSON" -d '{"version":"'"$VERSION"'"}' > /dev/null
curl -s -o /dev/null -X POST "$API/hosts/me/activation" "${as_host[@]}"   # 422 when already active: fine

# Renter: first login opens the account; license submitted by the renter, verified by staff.
RENTER=$(curl -sf -X PUT "$API/renters/me" "${as_renter[@]}" | id_of)
curl -sf -X PUT "$API/renters/me/driver-license" "${as_renter[@]}" -H "$JSON" \
  -d '{"number":"DL-123456","issuedOn":"2015-01-01","expiresOn":"2031-01-01"}' > /dev/null
curl -sf -X POST "$API/admin/renters/$RENTER/driver-license/verification" "${as_staff[@]}" > /dev/null

sleep 2   # Listing learns about the activated host from an event, asynchronously

create_listing() {
  local id
  id=$(curl -sf -X POST "$API/listings" "${as_host[@]}" -H "$JSON" -d "$1" | id_of)
  curl -sf -X POST "$API/listings/$id/publication" "${as_host[@]}" > /dev/null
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

cat <<OUT
Demo data created.
  Host   ana.host@example.com / host     id $HOST
  Renter bo.renter@example.com / renter  id $RENTER
  Listings: $L1 $L2 $L3

Log in at http://localhost:3000 with those users, or call the API with a token:
  TOKEN=\$(curl -s -d grant_type=password -d client_id=carsharing-dev-cli -d username=bo.renter@example.com \\
    -d password=renter $KEYCLOAK/realms/renters/protocol/openid-connect/token | jq -r .access_token)
  curl -H "Authorization: Bearer \$TOKEN" $API/renters/me
  curl "$API/listings/search?latitude=42.0&longitude=21.43&radiusKm=5"
OUT
