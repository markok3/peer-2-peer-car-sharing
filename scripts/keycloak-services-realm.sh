#!/usr/bin/env bash
# Local development setup (microservices migration, D13): the realm "services" holds the machine identities that call
# other services' /internal/** endpoints. Users never log in there. For a Keycloak that already imported its realms
# (realm files are imported only on Keycloak's first start) it:
#   - creates the realm services (no sign-up, no login theme, sslRequired none like the other local realms)
#   - adds (or updates) one confidential client per caller, client credentials only, with the secret the caller uses
#     locally (<client>-dev-secret, its application.yml) and an audience mapper adding carsharing-internal, the only
#     audience /internal/** accepts
# Callers today: carsharing-support (the support service asks Listing's listed cars, step 7) and carsharing-catalog
# (the catalog service asks Booking which cars are free, step 9), carsharing-accounts (Hosts ask Balances whether a
# host can be paid, step 10).
# Idempotent: safe to run again. Uses kcadm.sh inside the Keycloak container (deploy/compose must be up).
#
# Usage: ./scripts/keycloak-services-realm.sh
#        env: KEYCLOAK_CONTAINER (car-sharing-keycloak), KEYCLOAK_ADMIN_USER / KEYCLOAK_ADMIN_PASSWORD (admin / admin)
set -euo pipefail

CONTAINER="${KEYCLOAK_CONTAINER:-car-sharing-keycloak}"
ADMIN_USER="${KEYCLOAK_ADMIN_USER:-admin}"
ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
REALM=services
AUDIENCE=carsharing-internal
CALLERS=(carsharing-support carsharing-catalog carsharing-accounts)
CONFIG=/tmp/kcadm-carsharing-services.config

kcadm() { docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }

docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh config credentials --config "$CONFIG" \
  --server http://localhost:8080/auth --realm master --user "$ADMIN_USER" --password "$ADMIN_PASSWORD" >/dev/null

# 1. The realm.
if kcadm get "realms/$REALM" --fields realm >/dev/null 2>&1; then
  echo "Realm $REALM exists"
else
  kcadm create realms -s realm="$REALM" -s enabled=true -s registrationAllowed=false \
    -s 'displayName=Car sharing services' >/dev/null
  echo "Created realm $REALM"
fi
kcadm update "realms/$REALM" -s sslRequired=none -s accessTokenLifespan=300

# 2. One client per caller.
for CLIENT_ID in "${CALLERS[@]}"; do
  SECRET="$CLIENT_ID-dev-secret"
  ID=$(kcadm get clients -r "$REALM" -q clientId="$CLIENT_ID" --fields id --format csv --noquotes | tr -d '\r')
  SETTINGS=(-s publicClient=false -s clientAuthenticatorType=client-secret -s "secret=$SECRET"
    -s serviceAccountsEnabled=true -s directAccessGrantsEnabled=false -s standardFlowEnabled=false
    -s implicitFlowEnabled=false -s frontchannelLogout=false -s enabled=true
    -s 'attributes."client_credentials.use_refresh_token"=false'
    -s "name=$CLIENT_ID (service-to-service calls)")
  if [ -z "$ID" ]; then
    kcadm create clients -r "$REALM" -s clientId="$CLIENT_ID" "${SETTINGS[@]}" >/dev/null
    ID=$(kcadm get clients -r "$REALM" -q clientId="$CLIENT_ID" --fields id --format csv --noquotes | tr -d '\r')
    echo "  created client $CLIENT_ID"
  else
    kcadm update "clients/$ID" -r "$REALM" "${SETTINGS[@]}"
    echo "  updated client $CLIENT_ID"
  fi

  MAPPER=$(kcadm get "clients/$ID/protocol-mappers/models" -r "$REALM" --fields id,name --format csv --noquotes \
    | tr -d '\r' | awk -F, '$2 == "audience carsharing-internal" { print $1 }')
  if [ -z "$MAPPER" ]; then
    kcadm create "clients/$ID/protocol-mappers/models" -r "$REALM" -s 'name=audience carsharing-internal' \
      -s protocol=openid-connect -s protocolMapper=oidc-audience-mapper \
      -s "config.\"included.custom.audience\"=$AUDIENCE" -s 'config."access.token.claim"=true' \
      -s 'config."id.token.claim"=false' >/dev/null
    echo "  audience mapper $AUDIENCE added"
  fi
done

docker exec "$CONTAINER" rm -f "$CONFIG"
echo "Done."
