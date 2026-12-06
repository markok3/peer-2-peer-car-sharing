#!/bin/sh
# Creates Keycloak's own database and user (Keycloak creates its tables itself).
# Runs automatically on the first start of an empty data volume. For an existing volume run it once by hand:
#   docker compose -f docker-compose/docker-compose.yml exec postgres sh /docker-entrypoint-initdb.d/02-create-keycloak-database.sh
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<SQL
CREATE USER ${KEYCLOAK_DB_USER} WITH PASSWORD '${KEYCLOAK_DB_PASSWORD}';
CREATE DATABASE ${KEYCLOAK_DB_NAME} OWNER ${KEYCLOAK_DB_USER};
REVOKE ALL ON DATABASE ${KEYCLOAK_DB_NAME} FROM PUBLIC;
SQL
