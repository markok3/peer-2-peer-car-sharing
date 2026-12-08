#!/usr/bin/env bash
# Local development only: lets Keycloak answer plain HTTP from any address, for the realms master, renters, hosts and
# staff (sslRequired = none). The realm files already say so for renters, hosts and staff, but they are imported only on
# Keycloak's first start, and master is not in them.
#
# Why: with "external" (Keycloak's default) Keycloak accepts HTTP only from localhost and private addresses. Docker
# Desktop sometimes hands the Mac's calls to the container with a public source address (a VPN, a proxy, a network
# change), and then every login, token and key request fails with "HTTPS required".
#
# PRODUCTION: never run this there. Keycloak must sit behind HTTPS with sslRequired "external" (or "all").
#
# Idempotent: safe to run again. Uses kcadm.sh inside the Keycloak container, which reaches Keycloak on localhost, so
# it works even while the Mac's calls are refused.
#
# Usage: ./scripts/keycloak-dev-ssl.sh
#        env: KEYCLOAK_CONTAINER (car-sharing-keycloak), KEYCLOAK_ADMIN_USER / KEYCLOAK_ADMIN_PASSWORD (admin / admin)
set -euo pipefail

CONTAINER="${KEYCLOAK_CONTAINER:-car-sharing-keycloak}"
ADMIN_USER="${KEYCLOAK_ADMIN_USER:-admin}"
ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
CONFIG=/tmp/kcadm-carsharing.config

kcadm() { docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }

docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh config credentials --config "$CONFIG" \
  --server http://localhost:8080/auth --realm master --user "$ADMIN_USER" --password "$ADMIN_PASSWORD" >/dev/null

for REALM in master renters hosts staff; do
  kcadm update "realms/$REALM" -s sslRequired=NONE
  echo "Realm $REALM: sslRequired $(kcadm get "realms/$REALM" --fields sslRequired --format csv --noquotes | tr -d '\r')"
done
