#!/usr/bin/env bash
# Local development setup: lets the API change logins (name, email, password) from the app's own Settings forms.
# Brings a Keycloak that already imported its realms up to date with deploy/compose/keycloak/realms, because realm
# files are imported only on Keycloak's first start. For the realms renters and hosts it:
#   - adds (or updates) the confidential client carsharing-api-admin: service account on, password grant on,
#     browser login off, with the secret the API uses locally (<realm>-api-admin-dev-secret, application.yml)
#   - gives its service account the realm-management roles manage-users, view-users and query-users, and the client
#     the default client scope kc-admin-api (Keycloak 26.8 accepts Admin REST API tokens only with that audience)
#   - sets the realm password policy: length(10) and maxLength(128) and notUsername and notEmail
#   - adds the authentication flow "direct grant - password only" (username + password, no one-time code) and binds
#     it to that client's password grant, so the API can check the current password of a login that turned on
#     two-step verification too. The realm files cannot carry this flow, so run this script after a fresh import as
#     well.
# Idempotent: safe to run again. Uses kcadm.sh inside the Keycloak container (deploy/compose must be up).
#
# Usage: ./scripts/keycloak-admin-clients.sh
#        env: KEYCLOAK_CONTAINER (car-sharing-keycloak), KEYCLOAK_ADMIN_USER / KEYCLOAK_ADMIN_PASSWORD (admin / admin)
set -euo pipefail

CONTAINER="${KEYCLOAK_CONTAINER:-car-sharing-keycloak}"
ADMIN_USER="${KEYCLOAK_ADMIN_USER:-admin}"
ADMIN_PASSWORD="${KEYCLOAK_ADMIN_PASSWORD:-admin}"
CLIENT_ID=carsharing-api-admin
FLOW_ALIAS="direct grant - password only"
POLICY="length(10) and maxLength(128) and notUsername and notEmail"
CONFIG=/tmp/kcadm-carsharing.config

kcadm() { docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }

docker exec "$CONTAINER" /opt/keycloak/bin/kcadm.sh config credentials --config "$CONFIG" \
  --server http://localhost:8080/auth --realm master --user "$ADMIN_USER" --password "$ADMIN_PASSWORD" >/dev/null

for REALM in renters hosts; do
  echo "Realm $REALM"
  SECRET="$REALM-api-admin-dev-secret"

  # 1. The client.
  ID=$(kcadm get clients -r "$REALM" -q clientId="$CLIENT_ID" --fields id --format csv --noquotes | tr -d '\r')
  SETTINGS=(-s publicClient=false -s clientAuthenticatorType=client-secret -s "secret=$SECRET"
    -s serviceAccountsEnabled=true -s directAccessGrantsEnabled=true -s standardFlowEnabled=false
    -s implicitFlowEnabled=false -s frontchannelLogout=false -s enabled=true
    -s 'attributes."client_credentials.use_refresh_token"=false'
    -s 'name=Car sharing API (changes logins)')
  if [ -z "$ID" ]; then
    kcadm create clients -r "$REALM" -s clientId="$CLIENT_ID" "${SETTINGS[@]}" >/dev/null
    ID=$(kcadm get clients -r "$REALM" -q clientId="$CLIENT_ID" --fields id --format csv --noquotes | tr -d '\r')
    echo "  created client $CLIENT_ID"
  else
    kcadm update "clients/$ID" -r "$REALM" "${SETTINGS[@]}"
    echo "  updated client $CLIENT_ID"
  fi

  # 2. Its service account's roles (adding a role it already has changes nothing).
  kcadm add-roles -r "$REALM" --uusername "service-account-$CLIENT_ID" --cclientid realm-management \
    --rolename manage-users --rolename view-users --rolename query-users
  echo "  service account has manage-users, view-users, query-users"
  SCOPE_ID=$(kcadm get client-scopes -r "$REALM" --fields id,name --format csv --noquotes \
    | tr -d '\r' | awk -F, '$2 == "kc-admin-api" { print $1 }')
  kcadm update "clients/$ID/default-client-scopes/$SCOPE_ID" -r "$REALM"
  echo "  client scope kc-admin-api (audience of the Admin REST API)"

  # 3. The password policy (Keycloak checks it when a password is set).
  kcadm update "realms/$REALM" -s "passwordPolicy=$POLICY"
  echo "  password policy: $POLICY"

  # 4. A password-only grant flow for this client: the API only re-checks the password of someone already logged in.
  FLOW_ID=$(kcadm get authentication/flows -r "$REALM" --fields id,alias --format csv --noquotes \
    | tr -d '\r' | awk -F, -v alias="$FLOW_ALIAS" '$2 == alias { print $1 }')
  if [ -z "$FLOW_ID" ]; then
    kcadm create authentication/flows -r "$REALM" -s "alias=$FLOW_ALIAS" -s providerId=basic-flow \
      -s topLevel=true -s builtIn=false \
      -s 'description=Username and password only, no one-time code. Used by carsharing-api-admin to check a current password.' >/dev/null
    FLOW_PATH="authentication/flows/$(printf '%s' "$FLOW_ALIAS" | sed 's/ /%20/g')/executions"
    kcadm create "$FLOW_PATH/execution" -r "$REALM" -s provider=direct-grant-validate-username >/dev/null
    kcadm create "$FLOW_PATH/execution" -r "$REALM" -s provider=direct-grant-validate-password >/dev/null
    for EXECUTION in $(kcadm get "$FLOW_PATH" -r "$REALM" --fields id --format csv --noquotes | tr -d '\r'); do
      kcadm update "$FLOW_PATH" -r "$REALM" -b "{\"id\":\"$EXECUTION\",\"requirement\":\"REQUIRED\"}"
    done
    FLOW_ID=$(kcadm get authentication/flows -r "$REALM" --fields id,alias --format csv --noquotes \
      | tr -d '\r' | awk -F, -v alias="$FLOW_ALIAS" '$2 == alias { print $1 }')
    echo "  created flow \"$FLOW_ALIAS\""
  fi
  kcadm update "clients/$ID" -r "$REALM" -s "authenticationFlowBindingOverrides.direct_grant=$FLOW_ID"
  echo "  $CLIENT_ID checks passwords with \"$FLOW_ALIAS\""
done

docker exec "$CONTAINER" rm -f "$CONFIG"
echo "Done."
