#!/usr/bin/env bash
# Writes new image tags into the GitOps repository and pushes them: Argo CD deploys from there.
#   bump-gitops.sh <gitops checkout> <environment> <name>=<tag> [<name>=<tag> ...]
# Each tag goes to global.imageTags.<name> in environments/<environment>/images.yaml (yq, keeps the comments). The
# checkout is made with the write deploy key (secret GITOPS_DEPLOY_KEY), which can push to that repository only.
# Another repository's release may push at the same time: on a rejected push it rebases and tries again.
set -euo pipefail
dir=$1; environment=$2; shift 2
file="environments/$environment/images.yaml"
cd "$dir"
git config user.name "carsharing-ci"
git config user.email "carsharing-ci@users.noreply.github.com"

summary=""
for pair in "$@"; do
  name=${pair%%=*}; tag=${pair#*=}
  NAME=$name TAG=$tag yq -i '.global.imageTags[strenv(NAME)] = strenv(TAG)' "$file"
  summary="$summary $name $tag,"
done
summary=${summary%,}

if git diff --quiet; then echo "nothing to change in $file"; exit 0; fi
git add "$file"
git commit -q -m "chore(images): deploy$summary to $environment" \
  -m "From ${GITHUB_REPOSITORY:-a code repository} at ${GITHUB_SHA:-unknown}, run ${GITHUB_SERVER_URL:-}/${GITHUB_REPOSITORY:-}/actions/runs/${GITHUB_RUN_ID:-}"

for attempt in 1 2 3 4 5; do
  if git push -q origin HEAD:main; then echo "pushed:$summary"; exit 0; fi
  echo "push rejected (attempt $attempt), rebasing on the newest main"
  sleep $((attempt * 3))
  git pull -q --rebase origin main
done
echo "could not push to the GitOps repository" >&2
exit 1
