#!/usr/bin/env bash
# `docker buildx build` of web/Dockerfile that asks the next registry when one refuses a base image (#3202). buildx has a
# builder of its own: it doesn't see the images that `docker pull` fetched and asks the registry again for each platform, so
# pull-image.sh in front of it is not enough. Same registries, order and pauses as pull-image.sh; the digests stay the pinned
# ones. When the build itself fails, it stops at once.
# Usage, from the repository root: buildx-web.sh <arguments of docker buildx build, without -f>
set -euo pipefail
pin() { sed -n "s#^ARG $1=public\.ecr\.aws/docker/library/##p" web/Dockerfile; }
build=$(pin BUILD_BASE)
runtime=$(pin RUNTIME_BASE)
[ -n "$build" ] && [ -n "$runtime" ] || { echo "web/Dockerfile has no ECR Public pin in BUILD_BASE or RUNTIME_BASE" >&2; exit 2; }

temp="${RUNNER_TEMP:-${TMPDIR:-/tmp}}"
log=$(mktemp "$temp/buildx-web.XXXXXX")
trap 'rm -f "$log"' EXIT
# the registry that served an earlier build of this job goes first
served="$temp/buildx-web-registry"
first=$(cat "$served" 2>/dev/null || true)

for round in 1 2 3; do
  for prefix in $first public.ecr.aws/docker/library mirror.gcr.io/library docker.io/library; do
    if docker buildx build --progress=plain -f web/Dockerfile \
        --build-arg BUILD_BASE="$prefix/$build" --build-arg RUNTIME_BASE="$prefix/$runtime" "$@" 2>&1 | tee "$log"; then
      echo "$prefix" > "$served"
      echo "Base images from $prefix"
      exit 0
    fi
    # "failed to solve" says what stopped it: other ERROR lines come from writing the cache, also in a build that succeeds. A
    # failed RUN names its command there, which may hold any text
    reason=$(grep '^ERROR: .*failed to solve: ' "$log" | tail -n 1 || true)
    if grep -q 'failed to solve: process "' <<< "$reason" \
        || ! grep -qE 'failed to (resolve source metadata|do request|authorize|copy: )|toomanyrequests' <<< "$reason"; then
      echo "::error::the build itself failed, not a registry: no other registry is tried" >&2
      exit 1
    fi
    echo "::warning::$prefix refused a base image (round $round), trying the next registry" >&2
  done
  [ "$round" = 3 ] || sleep $((round * 10))
done
echo "::error::no registry served the base images" >&2
exit 1
