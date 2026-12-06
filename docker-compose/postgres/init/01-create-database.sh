#!/bin/sh
# Runs once, on the first start of an empty data volume.
# Creates the application database and its owner user.
# The module schemas (renters, hosts, listing, booking) are created by Flyway.
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<SQL
CREATE USER ${APP_DB_USER} WITH PASSWORD '${APP_DB_PASSWORD}';
CREATE DATABASE ${APP_DB_NAME} OWNER ${APP_DB_USER};
REVOKE ALL ON DATABASE ${APP_DB_NAME} FROM PUBLIC;
SQL
