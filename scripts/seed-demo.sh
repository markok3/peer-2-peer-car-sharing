#!/usr/bin/env bash
# Seeds demo data for showcasing: one host with three published cars (with photo links) and one verified renter.
# Photos are plain URLs (placeholder images from picsum.photos); there is no upload or storage yet.
#
# Usage: ./scripts/seed-demo.sh [base-url]     (default http://localhost:8080)
set -euo pipefail

API="${1:-http://localhost:8080}/api/v1"
JSON='Content-Type: application/json'
SUFFIX=$(date +%s)   # keeps emails unique, so the script can be run more than once

id_of() { grep -o '"id":"[^"]*"' | head -1 | cut -d'"' -f4; }

HOST=$(curl -sf -X POST "$API/hosts" -H "$JSON" \
  -d '{"firstName":"Ana","lastName":"Host","email":"ana.'"$SUFFIX"'@example.com"}' | id_of)
RENTER=$(curl -sf -X POST "$API/renters" -H "$JSON" \
  -d '{"firstName":"Bo","lastName":"Renter","email":"bo.'"$SUFFIX"'@example.com"}' | id_of)
curl -sf -X PUT "$API/renters/$RENTER/driver-license" -H "X-Account-Id: $RENTER" -H "$JSON" \
  -d '{"number":"DL-'"$SUFFIX"'","issuedOn":"2015-01-01","expiresOn":"2031-01-01"}' > /dev/null
curl -sf -X POST "$API/renters/$RENTER/driver-license/verification" > /dev/null

sleep 2   # Listing learns about the new host account from an event, asynchronously

create_listing() {
  local id
  id=$(curl -sf -X POST "$API/listings" -H "X-Account-Id: $HOST" -H "$JSON" -d "$1" | id_of)
  curl -sf -X POST "$API/listings/$id/publication" -H "X-Account-Id: $HOST" > /dev/null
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
  Host   (X-Account-Id): $HOST
  Renter (X-Account-Id): $RENTER
  Listings: $L1 $L2 $L3

Try:
  curl "$API/listings/search?latitude=42.0&longitude=21.43&radiusKm=5"
  curl "$API/listings/$L1"
OUT
