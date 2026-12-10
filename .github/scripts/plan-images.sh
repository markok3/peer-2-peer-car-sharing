#!/usr/bin/env bash
# Which deployables get a new image, as a JSON array for a build matrix: [{"name","path","version"}, ...].
# Arguments: what was released (release-please's paths_released: gateway, services/trips, shared-lib, contracts) or,
# from the manual run, deployable names (trips gateway) or "all".
#   - a deployable is built at its version in .release-please-manifest.json;
#   - a library (shared-lib, contracts) rebuilds every deployable whose pom.xml depends on one of its jars, each at its
#     own current version (the image tag still changes: it ends in the commit, <version>-<sha>).
set -euo pipefail
cd "$(dirname "$0")/../.."

DEPLOYABLES="gateway services/trips services/media services/notifications services/community services/support services/catalog services/accounts"
LIBRARIES="shared-lib contracts"
declare -A chosen=()

artifact_ids() {
  find "$1" -name pom.xml -not -path '*/target/*' -exec python3 -c '
import sys, xml.etree.ElementTree as ET
for f in sys.argv[1:]:
    print(ET.parse(f).getroot().find("{http://maven.apache.org/POM/4.0.0}artifactId").text)' {} + | tr -d '\r'
}

for arg in "$@"; do
  if [ "$arg" = all ]; then
    for d in $DEPLOYABLES; do chosen[$d]=1; done
  elif [[ " $LIBRARIES " == *" $arg "* ]]; then
    ids=$(artifact_ids "$arg")
    for d in $DEPLOYABLES; do
      for id in $ids; do
        if grep -q "<artifactId>$id</artifactId>" "$d/pom.xml"; then chosen[$d]=1; break; fi
      done
    done
  else
    found=false
    for d in $DEPLOYABLES; do
      if [ "$arg" = "$d" ] || [ "$arg" = "$(basename "$d")" ]; then chosen[$d]=1; found=true; fi
    done
    [ "$found" = true ] || { echo "unknown deployable or library: $arg" >&2; exit 1; }
  fi
done

for d in $DEPLOYABLES; do
  [ -n "${chosen[$d]:-}" ] || continue
  jq -n --arg name "$(basename "$d")" --arg path "$d" \
    --arg version "$(jq -r --arg p "$d" '.[$p]' .release-please-manifest.json)" \
    '{name: $name, path: $path, version: $version}'
done | jq -s -c .
