#!/usr/bin/env bash
# Local development setup: points the staff realm's login client at the separate staff app
# (peer-2-peer-car-sharing-staff, http://localhost:3001). Realm files are imported only on Keycloak's first start,
# so a Keycloak that already imported the staff realm keeps the old redirect (the renter and host app on :3000)
# until this script runs. It updates the client carsharing-web of the realm staff:
#   - redirect URI   http://localhost:3001/api/auth/callback/keycloak-staff
#   - web origin     http://localhost:3001
#   - post-logout    http://localhost:3001/*
# Idempotent: safe to run again. Uses kcadm.sh inside the Keycloak container (deploy/compose must be up), or inside
# the cluster's Keycloak pod with KEYCLOAK_EXEC.
#
# Usage: ./scripts/keycloak-staff-app.sh
#        env: KEYCLOAK_CONTAINER (car-sharing-keycloak), KEYCLOAK_ADMIN_USER / KEYCLOAK_ADMIN_PASSWORD (admin / admin),
#             STAFF_APP_URL (http://localhost:3001),
#             KEYCLOAK_EXEC (how to run a command next to Keycloak; default docker exec $KEYCLOAK_CONTAINER)
# The local cluster (the gitops repository, staff console at global.staffPublicUrl), whose Keycloak imported the realm before:
#   KEYCLOAK_EXEC="kubectl -n carsharing exec deploy/keycloak --" STAFF_APP_URL=http://staff.localhost:8070 \
#     ./scripts/keycloak-staff-app.sh
set -euo pipefail

CONTAINER="${KEYCLOAK_CONTAINER:-car-sharing-keycloak}"
ADMIN_USER="${KEYCLOAK_ADMIN_USER:-admin}"
ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
STAFF_APP_URL="${STAFF_APP_URL:-http://localhost:3001}"
REALM=staff
CLIENT_ID=carsharing-web
CONFIG=/tmp/kcadm-carsharing.config
EXEC="${KEYCLOAK_EXEC:-docker exec $CONTAINER}"

# shellcheck disable=SC2086
kcadm() { $EXEC /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }

# shellcheck disable=SC2086
$EXEC /opt/keycloak/bin/kcadm.sh config credentials --config "$CONFIG" \
  --server http://localhost:8080/auth --realm master --user "$ADMIN_USER" --password "$ADMIN_PASSWORD" >/dev/null

ID=$(kcadm get clients -r "$REALM" -q clientId="$CLIENT_ID" --fields id --format csv --noquotes | tr -d '\r')
if [ -z "$ID" ]; then
  echo "Client $CLIENT_ID not found in realm $REALM: import deploy/compose/keycloak/realms/staff-realm.json first" >&2
  exit 1
fi

kcadm update "clients/$ID" -r "$REALM" \
  -s "redirectUris=[\"$STAFF_APP_URL/api/auth/callback/keycloak-staff\"]" \
  -s "webOrigins=[\"$STAFF_APP_URL\"]" \
  -s "attributes.\"post.logout.redirect.uris\"=$STAFF_APP_URL/*"
echo "Realm $REALM: client $CLIENT_ID now redirects to $STAFF_APP_URL"
