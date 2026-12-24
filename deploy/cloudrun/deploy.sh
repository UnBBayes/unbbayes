#!/usr/bin/env bash
# Deploys the web version to Google Cloud Run (#1266). Run it from the repository root after the
# one-time setup in docs/developer/web-hosting.md. Nothing secret is read or printed here: the
# database password is in Secret Manager as "unbbayes-db-password".
#
# The modes (#1874, #2247), in the order a release uses them. HEAD must be a published release's web-v* tag in all of
# them but GATE_DROP; needs gcloud and the gh CLI, signed in.
#
#   Build: builds the tag's image and deploys nothing. GATE and PREVIEW use that image, and build it if it is missing:
#     PROJECT=unbbayes BUILD=1 deploy/cloudrun/deploy.sh
#
#   Gate copy: starts the image as a service of its own, unbbayes-web-gate, with an empty database that lives and dies
#   with it (service-gate.yaml), for the release gate's flows that create networks. It knows nothing of the live
#   database, and refuses to run when it is given its address. Drop it when the gate has run:
#     PROJECT=unbbayes GATE=1 deploy/cloudrun/deploy.sh
#     PROJECT=unbbayes GATE_DROP=1 deploy/cloudrun/deploy.sh
#
#   Preview, no traffic: deploys the tag's image as a new revision with 0% traffic under a
#   Cloud Run tag, so the web release gate runs on the deployed candidate before anyone sees it. The new
#   revision copies the live service's settings (database included), so no database values are needed:
#     PROJECT=unbbayes PREVIEW=v110 deploy/cloudrun/deploy.sh
#
#   Promote: sends 100% of traffic to that tag once the gate has passed and the go is given (at least an
#   hour after the preview, PLAYBOOK §5). Prints the rollback line:
#     PROJECT=unbbayes PROMOTE=v110 deploy/cloudrun/deploy.sh
#
#   Direct (the first deploy, or a change to service.yaml): builds the image and replaces the whole service
#   from service.yaml, which moves 100% of traffic at once:
#     PROJECT=my-project DATABASE_URL='jdbc:postgresql://HOST/neondb?sslmode=require' \
#     DATABASE_USER=neondb_owner deploy/cloudrun/deploy.sh
set -euo pipefail
: "${PROJECT:?Google Cloud project id}"
PREVIEW="${PREVIEW:-}"
PROMOTE="${PROMOTE:-}"
BUILD="${BUILD:-}"
GATE="${GATE:-}"
GATE_DROP="${GATE_DROP:-}"
modes=0
for mode in "$PREVIEW" "$PROMOTE" "$BUILD" "$GATE" "$GATE_DROP"; do
  [ -z "$mode" ] || modes=$((modes + 1))
done
if [ "$modes" -gt 1 ]; then
  echo "refusing: set one of BUILD, GATE, GATE_DROP, PREVIEW and PROMOTE, not several." >&2
  exit 1
fi
for mode in "$BUILD" "$GATE" "$GATE_DROP"; do
  if [ -n "$mode" ] && [ "$mode" != 1 ]; then
    echo "refusing: BUILD, GATE and GATE_DROP take the value 1, not \"$mode\"." >&2
    exit 1
  fi
done
if [ -n "$GATE" ] && [ -n "${DATABASE_URL:-}${DATABASE_USER:-}" ]; then
  echo "refusing: the gate copy has a database of its own. Unset DATABASE_URL and DATABASE_USER." >&2
  exit 1
fi
for name in "$PREVIEW" "$PROMOTE"; do
  # A Cloud Run tag becomes part of a host name: lower-case letters, digits and dashes, starting with a letter.
  if [ -n "$name" ] && ! [[ "$name" =~ ^[a-z][a-z0-9-]{0,45}$ ]]; then
    echo "refusing: \"$name\" is not a valid Cloud Run tag (lower-case letters, digits, dashes; starts with a letter)." >&2
    exit 1
  fi
done
if [ "$modes" -eq 0 ]; then
  : "${DATABASE_URL:?JDBC URL of the Neon database (with ?sslmode=require)}"
  : "${DATABASE_USER:?database user}"
fi
# us-east4 (Virginia) sits next to Neon's AWS us-east-1, so each query stays in the region
REGION="${REGION:-us-east4}"
REPO="${REPO:-unbbayes}"
SERVICE=unbbayes-web
# The gate copy's name and account are fixed, so that GATE_DROP can never delete the live service.
GATE_SERVICE=unbbayes-web-gate
GATE_ACCOUNT="$GATE_SERVICE@$PROJECT.iam.gserviceaccount.com"
# The public origin; a preview adds its own tag URL to the WebSocket's allowed origins (#1866, #1874).
HOSTED_ORIGIN="${HOSTED_ORIGIN:-https://web.unbbayes.org}"

# Dropping deploys nothing, so it works from any checkout.
if [ -n "$GATE_DROP" ]; then
  gcloud run services delete "$GATE_SERVICE" --project "$PROJECT" --region "$REGION" --quiet
  echo "dropped $GATE_SERVICE and its database"
  exit 0
fi

# A forgotten gate copy costs little, since it scales to zero, but it is a public server nobody looks after.
warn_gate_copy() {
  if gcloud run services describe "$GATE_SERVICE" --project "$PROJECT" --region "$REGION" --format 'value(metadata.name)' 2>/dev/null \
      | grep -q .; then
    echo "WARNING: the gate copy $GATE_SERVICE still exists. Drop it: PROJECT=$PROJECT GATE_DROP=1 deploy/cloudrun/deploy.sh" >&2
  fi
}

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

# The URL of a Cloud Run tag on this service, empty when the tag does not exist.
tag_url() {
  gcloud run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" \
    --format "value(status.traffic.filter(tag=$1).url)" 2>/dev/null | head -1
}

if [ -n "$PROMOTE" ]; then
  url="$(tag_url "$PROMOTE")"
  if [ -z "$url" ]; then
    echo "refusing: the service has no tag \"$PROMOTE\". Deploy it first with PREVIEW=$PROMOTE." >&2
    exit 1
  fi
  previous="$(gcloud run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" \
    --format 'value(status.traffic.filter(percent=100).revisionName)' | head -1)"
  echo "promoting tag $PROMOTE ($url) to 100% of traffic; previous revision: ${previous:-unknown}"
  gcloud run services update-traffic "$SERVICE" --project "$PROJECT" --region "$REGION" --to-tags "$PROMOTE=100"
  echo "promoted. Check: SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $HOSTED_ORIGIN"
  echo "rollback: gcloud run services update-traffic $SERVICE --project $PROJECT --region $REGION --to-revisions ${previous:-<previous-revision>}=100"
  # The promoted revision still lists the preview's tag URL among its allowed WebSocket origins. That URL
  # serves this same revision, so allowing it opens nothing new; the next preview replaces the list.
  warn_gate_copy
  exit 0
fi

# gcloud builds submit uploads the working tree, so a modified or untracked file would be built into an
# image labelled as the release: the checkout must be clean.
if [ -n "$(git status --porcelain --untracked-files=normal)" ]; then
  echo "refusing: the working tree is not clean (modified or untracked files). Use a fresh checkout of $RELEASE_TAG." >&2
  git status --short >&2
  exit 1
fi
echo "deploying release $RELEASE_TAG ($(git rev-parse --short HEAD)) to project $PROJECT${PREVIEW:+ as a no-traffic preview, tag $PREVIEW}${GATE:+ as the gate copy $GATE_SERVICE}${BUILD:+: only the image}"
# Always the commit, never a TAG from the environment: an image that exists under this name is used without a build.
TAG="$(git rev-parse --short HEAD)"
IMAGE="$REGION-docker.pkg.dev/$PROJECT/$REPO/unbbayes-web:$TAG"

# The build config goes in a real file: gcloud refuses --tag together with --config, and a
# process-substitution path (<(...)) isn't reliably uploaded with the source.
# DOCKER_BUILDKIT=1: web/Dockerfile's build stage is `FROM --platform=$BUILDPLATFORM` (the multi-arch image,
# #2180). Only BuildKit sets $BUILDPLATFORM; the classic builder that gcr.io/cloud-builders/docker runs by
# default leaves it empty and fails at step 1 ("failed to parse platform"), as the web-v1.1.0 deploy did.
build_config="$(mktemp)"
rendered="$(mktemp)"
trap 'rm -f "$build_config" "$rendered"' EXIT
# COMMIT: the upload has no .git, so the commit /api/info shows (#1392) comes in as a build argument, as in
# web-release.yml; without it the image says "unknown".
printf 'steps:\n- name: gcr.io/cloud-builders/docker\n  env: ["DOCKER_BUILDKIT=1"]\n  args: [build, -f, web/Dockerfile, --build-arg, "COMMIT=%s", -t, "%s", .]\nimages: ["%s"]\n' \
  "$(git rev-parse --short HEAD)" "$IMAGE" "$IMAGE" > "$build_config"
# The image's tag is the commit, so one that is there already is this release's: the gate copy and the preview then run
# the very same image.
if [ -n "$GATE$PREVIEW" ] && gcloud artifacts docker images describe "$IMAGE" --project "$PROJECT" >/dev/null 2>&1; then
  echo "using the image that is already built: $IMAGE"
else
  gcloud builds submit --project "$PROJECT" --region "$REGION" --config "$build_config" .
fi
if [ -n "$BUILD" ]; then
  echo "built: $IMAGE"
  echo "then:  PROJECT=$PROJECT GATE=1 deploy/cloudrun/deploy.sh"
  exit 0
fi

if [ -n "$GATE" ]; then
  if ! gcloud iam service-accounts describe "$GATE_ACCOUNT" --project "$PROJECT" >/dev/null 2>&1; then
    echo "refusing: no service account $GATE_ACCOUNT. Without it the copy would run as the live service's account, which" >&2
    echo "may read the live database's password. Create it once (docs/developer/web-hosting.md, \"The gate copy\")." >&2
    exit 1
  fi
  # Known before the service exists, so the server can start with its own address among the allowed origins (#1866).
  number="$(gcloud projects describe "$PROJECT" --format 'value(projectNumber)')"
  if ! [[ "$number" =~ ^[0-9]+$ ]]; then
    echo "refusing: could not read the number of project $PROJECT, which is part of the copy's address." >&2
    exit 1
  fi
  gate_url="https://$GATE_SERVICE-$number.$REGION.run.app"
  # For this one database. A new start of the service is a new, empty database with a new password.
  password="$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')"
  IMAGE="$IMAGE" GATE_URL="$gate_url" GATE_ACCOUNT="$GATE_ACCOUNT" GATE_PASSWORD="$password" \
    envsubst '${IMAGE} ${GATE_URL} ${GATE_ACCOUNT} ${GATE_PASSWORD}' < deploy/cloudrun/service-gate.yaml > "$rendered"
  gcloud run services replace "$rendered" --project "$PROJECT" --region "$REGION"
  gcloud run services add-iam-policy-binding "$GATE_SERVICE" --project "$PROJECT" --region "$REGION" \
    --member=allUsers --role=roles/run.invoker >/dev/null
  echo "gate copy: $gate_url"
  echo "check:     SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $gate_url"
  echo "It starts empty again after about 15 minutes without a visit: run the gate in one go."
  echo "DROP IT when the gate has run: PROJECT=$PROJECT GATE_DROP=1 deploy/cloudrun/deploy.sh"
  exit 0
fi

if [ -n "$PREVIEW" ]; then
  # The tag URL is https://<tag>---<service host>; the service host comes from the live service's URL.
  service_url="$(gcloud run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" --format 'value(status.url)')"
  preview_url="https://$PREVIEW---${service_url#https://}"
  # The WebSocket accepts only the listed origins, so the preview needs its own URL there or every editor
  # session on it gets 403 (#1866). "^@^" makes @ the list separator, because the value holds a comma.
  gcloud run deploy "$SERVICE" --project "$PROJECT" --region "$REGION" --image "$IMAGE" \
    --no-traffic --tag "$PREVIEW" \
    --update-env-vars "^@^UNBBAYES_WEB_ALLOWED_ORIGINS=$HOSTED_ORIGIN,$preview_url"
  url="$(tag_url "$PREVIEW")"
  echo "preview deployed with 0% traffic: ${url:-$preview_url}"
  echo "deployed at: $(date -u +%Y-%m-%dT%H:%M:%SZ) (the go comes at least 60 minutes later, PLAYBOOK §5)"
  echo "check:       SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh ${url:-$preview_url}"
  echo "then:        PROJECT=$PROJECT PROMOTE=$PREVIEW deploy/cloudrun/deploy.sh"
  warn_gate_copy
  exit 0
fi

IMAGE="$IMAGE" DATABASE_URL="$DATABASE_URL" DATABASE_USER="$DATABASE_USER" \
  envsubst '${IMAGE} ${DATABASE_URL} ${DATABASE_USER}' < deploy/cloudrun/service.yaml > "$rendered"
gcloud run services replace "$rendered" --project "$PROJECT" --region "$REGION"
gcloud run services add-iam-policy-binding "$SERVICE" --project "$PROJECT" --region "$REGION" \
  --member=allUsers --role=roles/run.invoker >/dev/null
url="$(gcloud run services describe "$SERVICE" --project "$PROJECT" --region "$REGION" --format 'value(status.url)')"
echo "deployed: $url"
echo "check:    SMOKE_ALLOW_REMOTE=1 tools/release/web/smoke-test.sh $url"
