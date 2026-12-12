#!/usr/bin/env bash
# Deploys the web version to Google Cloud Run (#1266). Run it from the repository root after the
# one-time setup in docs/developer/web-hosting.md. Nothing secret is read or printed here: the
# database password is in Secret Manager as "unbbayes-db-password".
#   PROJECT=my-project DATABASE_URL='jdbc:postgresql://HOST/neondb?sslmode=require' \
#   DATABASE_USER=neondb_owner deploy/cloudrun/deploy.sh
# HEAD must be a published release's web-v* tag (see the check below); needs the gh CLI, signed in.
set -euo pipefail
: "${PROJECT:?Google Cloud project id}"
: "${DATABASE_URL:?JDBC URL of the Neon database (with ?sslmode=require)}"
: "${DATABASE_USER:?database user}"
# us-east4 (Virginia) sits next to Neon's AWS us-east-1, so each query stays in the region
REGION="${REGION:-us-east4}"
REPO="${REPO:-unbbayes}"

# Only releases are deployed (Rommel's rule): HEAD must be exactly a web-v* tag whose GitHub release is
# published (not a draft). --allow-untagged skips that for a TEST project; it is refused for "unbbayes",
# the public copy.
ALLOW_UNTAGGED=false
if [ "${1:-}" = "--allow-untagged" ]; then ALLOW_UNTAGGED=true; fi
RELEASE_TAG="$(git describe --tags --exact-match HEAD 2>/dev/null || true)"
case "$RELEASE_TAG" in
  web-v*)
    draft="$(gh release view "$RELEASE_TAG" --json isDraft -q .isDraft 2>/dev/null || echo missing)"
    if [ "$draft" != "false" ]; then
      echo "refusing: $RELEASE_TAG has no published GitHub release (state: $draft). Publish it first." >&2
      exit 1
    fi ;;
  *)
    if [ "$ALLOW_UNTAGGED" != true ]; then
      echo "refusing: HEAD is not a web-v* tag. Check out the release's tag (git checkout web-v1.0.0), or" >&2
      echo "use --allow-untagged on a test project." >&2
      exit 1
    fi
    if [ "$PROJECT" = "unbbayes" ]; then
      echo "refusing: --allow-untagged is never allowed for the public project unbbayes." >&2
      exit 1
    fi ;;
esac
TAG="${TAG:-$(git rev-parse --short HEAD)}"
IMAGE="$REGION-docker.pkg.dev/$PROJECT/$REPO/unbbayes-web:$TAG"

# The build config goes in a real file: gcloud refuses --tag together with --config, and a
# process-substitution path (<(...)) isn't reliably uploaded with the source.
build_config="$(mktemp)"
rendered="$(mktemp)"
trap 'rm -f "$build_config" "$rendered"' EXIT
printf 'steps:\n- name: gcr.io/cloud-builders/docker\n  args: [build, -f, web/Dockerfile, -t, "%s", .]\nimages: ["%s"]\n' \
  "$IMAGE" "$IMAGE" > "$build_config"
gcloud builds submit --project "$PROJECT" --region "$REGION" --config "$build_config" .

IMAGE="$IMAGE" DATABASE_URL="$DATABASE_URL" DATABASE_USER="$DATABASE_USER" \
  envsubst '${IMAGE} ${DATABASE_URL} ${DATABASE_USER}' < deploy/cloudrun/service.yaml > "$rendered"
gcloud run services replace "$rendered" --project "$PROJECT" --region "$REGION"
gcloud run services add-iam-policy-binding unbbayes-web --project "$PROJECT" --region "$REGION" \
  --member=allUsers --role=roles/run.invoker >/dev/null
url="$(gcloud run services describe unbbayes-web --project "$PROJECT" --region "$REGION" --format 'value(status.url)')"
echo "deployed: $url"
echo "check:    SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $url"
