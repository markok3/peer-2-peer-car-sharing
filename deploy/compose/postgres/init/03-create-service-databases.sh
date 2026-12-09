#!/bin/sh
# One database and one user per extracted service (migration plan D7): carsharing_media (step 4) and
# carsharing_notifications (step 5), carsharing_community (step 6), carsharing_support (step 7),
# carsharing_catalog (step 9), carsharing_accounts (step 10). Runs on the
# first start of an empty data volume; safe to run again. For an existing volume run it once by hand, for example for
# the side-by-side stack's database:
#   docker exec -e MEDIA_DB_NAME=carsharing_ms_media -e NOTIFICATIONS_DB_NAME=carsharing_ms_notifications \
#     -e COMMUNITY_DB_NAME=carsharing_ms_community -e SUPPORT_DB_NAME=carsharing_ms_support \
#     -e CATALOG_DB_NAME=carsharing_ms_catalog -e ACCOUNTS_DB_NAME=carsharing_ms_accounts \
#     car-sharing-postgres sh /docker-entrypoint-initdb.d/03-create-service-databases.sh
# (main's container mounts main's checkout: copy the file in with docker cp if it is not there yet)
set -eu

create() {
  db="$1"; user="$2"; password="$3"
  psql -v ON_ERROR_STOP=1 --username "${POSTGRES_USER:-postgres}" --dbname postgres <<SQL
SELECT format('CREATE USER %I WITH PASSWORD %L', '${user}', '${password}')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = '${user}')\gexec
SELECT format('CREATE DATABASE %I OWNER %I', '${db}', '${user}')
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = '${db}')\gexec
REVOKE ALL ON DATABASE "${db}" FROM PUBLIC;
SQL
}

create "${MEDIA_DB_NAME:-carsharing_media}" "${MEDIA_DB_USER:-carsharing_media}" "${MEDIA_DB_PASSWORD:-carsharing}"
create "${NOTIFICATIONS_DB_NAME:-carsharing_notifications}" "${NOTIFICATIONS_DB_USER:-carsharing_notifications}" \
  "${NOTIFICATIONS_DB_PASSWORD:-carsharing}"
create "${COMMUNITY_DB_NAME:-carsharing_community}" "${COMMUNITY_DB_USER:-carsharing_community}" \
  "${COMMUNITY_DB_PASSWORD:-carsharing}"
create "${SUPPORT_DB_NAME:-carsharing_support}" "${SUPPORT_DB_USER:-carsharing_support}" \
  "${SUPPORT_DB_PASSWORD:-carsharing}"
create "${CATALOG_DB_NAME:-carsharing_catalog}" "${CATALOG_DB_USER:-carsharing_catalog}" \
  "${CATALOG_DB_PASSWORD:-carsharing}"
create "${ACCOUNTS_DB_NAME:-carsharing_accounts}" "${ACCOUNTS_DB_USER:-carsharing_accounts}" \
  "${ACCOUNTS_DB_PASSWORD:-carsharing}"
