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
# published (not a draft). There is no override.
RELEASE_TAG="$(git describe --tags --exact-match HEAD 2>/dev/null || true)"
case "$RELEASE_TAG" in
  web-v*) ;;
  *)
    echo "refusing: HEAD is not a web-v* release tag. Check out the release's tag (git checkout web-v1.0.0)." >&2
    exit 1 ;;
esac
draft="$(gh release view "$RELEASE_TAG" --json isDraft -q .isDraft 2>/dev/null || echo missing)"
if [ "$draft" != "false" ]; then
  echo "refusing: $RELEASE_TAG has no published GitHub release (state: $draft). Publish it first." >&2
  exit 1
fi
# gcloud builds submit uploads the working tree, so a modified or untracked file would be built into an
# image labelled as the release: the checkout must be clean.
if [ -n "$(git status --porcelain --untracked-files=normal)" ]; then
  echo "refusing: the working tree is not clean (modified or untracked files). Use a fresh checkout of $RELEASE_TAG." >&2
  git status --short >&2
  exit 1
fi
echo "deploying release $RELEASE_TAG ($(git rev-parse --short HEAD)) to project $PROJECT"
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
