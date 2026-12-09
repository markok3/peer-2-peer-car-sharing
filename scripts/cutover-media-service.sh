#!/usr/bin/env bash
# Migration step 4 cutover: move Media's data from the monolith's database to the media service's
# (docs/architecture/migration-step-4-media-service-v1.md, section "Cutover"). Written for the side-by-side stack
# (deploy/compose/docker-compose.side-by-side.yml); the names are variables for any other environment.
#
# Before: the new images are built (./mvnw -DskipTests package jib:dockerBuild) and the service's database exists
# (deploy/compose/postgres/init/03-create-service-databases.sh). The old monolith still runs Media.
set -euo pipefail

COMPOSE="docker compose -f deploy/compose/docker-compose.side-by-side.yml --profile apps"
PG=${PG:-car-sharing-postgres}
KAFKA=${KAFKA:-car-sharing-ms-kafka}
BOOTSTRAP=${BOOTSTRAP:-kafka-ms:19092}
MONOLITH_DB=${MONOLITH_DB:-carsharing_ms_s1}
MEDIA_DB=${MEDIA_DB:-carsharing_ms_media}
MONOLITH_DB_USER=${MONOLITH_DB_USER:-carsharing_app}
GROUP=${GROUP:-carsharing-monolith}

psql_in() { docker exec -i "$PG" psql -U postgres -v ON_ERROR_STOP=1 -q -d "$1"; }
value_in() { docker exec "$PG" psql -U postgres -At -d "$1" -c "$2"; }

echo "1. No image half-processed: no open publication for a Media listener in the monolith"
open=$(value_in "$MONOLITH_DB" "select count(*) from public.event_publication
  where completion_date is null and listener_id like 'com.carsharing.media.%'")
[ "$open" = "0" ] || { echo "   $open open Media publications, wait and run again"; exit 1; }

echo "2. Start the media service on its empty database (Flyway V1 platform, V2 media)"
$COMPOSE up -d --no-deps media-ms
until docker inspect -f '{{.State.Health.Status}}' car-sharing-ms-media 2>/dev/null | grep -q healthy; do sleep 3; done

echo "3. Maintenance: stop the monolith (locally the whole API is down for a minute; in production the gateway's"
echo "   media routes answer 503 instead)"
$COMPOSE stop monolith-ms

echo "4. Copy the audit.revisions rows media.images_aud refers to (same ids; first, for the foreign key) and move the"
echo "   sequence past them"
docker exec "$PG" psql -U postgres -At -d "$MONOLITH_DB" -c "copy (select r.* from audit.revisions r
  where r.id in (select distinct rev from media.images_aud)) to stdout" \
  | docker exec -i "$PG" psql -U postgres -v ON_ERROR_STOP=1 -q -d "$MEDIA_DB" -c "copy audit.revisions from stdin"
value_in "$MEDIA_DB" "select setval('audit.revisions_id_seq', greatest((select max(id) from audit.revisions), 1))" >/dev/null

echo "5. Copy media.images and media.images_aud"
docker exec "$PG" pg_dump -U postgres --data-only --schema=media "$MONOLITH_DB" | psql_in "$MEDIA_DB"

echo "   images: $(value_in "$MEDIA_DB" 'select count(*) from media.images'),"\
  "history rows: $(value_in "$MEDIA_DB" 'select count(*) from media.images_aud'),"\
  "revisions: $(value_in "$MEDIA_DB" 'select count(*) from audit.revisions')"

echo "6. The monolith's relay starts reading carsharing.media.images at its end: older records are its own events"
docker exec "$KAFKA" /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server "$BOOTSTRAP" --group "$GROUP" \
  --reset-offsets --to-latest --topic carsharing.media.images --execute >/dev/null

echo "7. Start the monolith with Media switched off and the relay on, and the gateway with the media routes"
$COMPOSE up -d --no-deps --force-recreate monolith-ms gateway-ms

echo "8. The monolith's media tables become read-only"
value_in "$MONOLITH_DB" "revoke insert, update, delete on all tables in schema media from $MONOLITH_DB_USER" >/dev/null
echo "done"
