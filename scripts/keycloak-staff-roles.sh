#!/usr/bin/env bash
# Local development setup (support v6): adds the realm role SUPERVISOR to the staff realm and gives it to staff members.
# Supervisors may terminate renter and host accounts and read the staff audit log; every staff member keeps STAFF.
# Realm files are imported only on Keycloak's first start, so a Keycloak that already imported the staff realm has
# no SUPERVISOR role until this script runs. Idempotent: safe to run again. Uses kcadm.sh inside the Keycloak
# container (deploy/compose must be up). Staff members sign out and in again to get the role in their token.
#
# Usage: ./scripts/keycloak-staff-roles.sh [username ...]     (default: admin@example.com)
#        env: KEYCLOAK_CONTAINER (car-sharing-keycloak), KEYCLOAK_ADMIN_USER / KEYCLOAK_ADMIN_PASSWORD (admin / admin)
set -euo pipefail

CONTAINER="${KEYCLOAK_CONTAINER:-car-sharing-keycloak}"
ADMIN_USER="${KEYCLOAK_ADMIN_USER:-admin}"
ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
REALM=staff
ROLE=SUPERVISOR
CONFIG=/tmp/kcadm-carsharing.config

kcadm() { docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }

docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh config credentials --config "$CONFIG" \
  --server http://localhost:8080/auth --realm master --user "$ADMIN_USER" --password "$ADMIN_PASSWORD" >/dev/null

if ! kcadm get "roles/$ROLE" -r "$REALM" >/dev/null 2>&1; then
  kcadm create roles -r "$REALM" -s name="$ROLE" \
    -s 'description=Support supervisor: terminates accounts and reads the staff audit log (support v6).' >/dev/null
  echo "Realm $REALM: role $ROLE created"
fi

USERS=("$@")
if [ "${#USERS[@]}" -eq 0 ]; then
  USERS=(admin@example.com)
fi
for USERNAME in "${USERS[@]}"; do
  kcadm add-roles -r "$REALM" --uusername "$USERNAME" --rolename "$ROLE"
  echo "Realm $REALM: $USERNAME is a $ROLE"
done
