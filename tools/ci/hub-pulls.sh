#!/usr/bin/env bash
# Fails if this job fetched an image from Docker Hub that pull-image.sh didn't fetch (#3202). A test library can bring its
# own: Testcontainers did so with testcontainers/ryuk and postgres, and a 403 from Docker Hub took a PR out of the queue.
# Usage: hub-pulls.sh <image>...   (what pull-image.sh printed in this job; it may have fallen back to Docker Hub)
#
# It reads the Docker daemon's own events: images that came with the runner have none, and `docker image ls` can't tell,
# since `docker tag` gives an image from a mirror a Docker Hub name and digest.
set -euo pipefail
[ $# -gt 0 ] || { echo "usage: hub-pulls.sh <image that pull-image.sh printed>..." >&2; exit 2; }

# an image as the events name it: no docker.io/, no docker.io/library/, no tag in front of a digest
plain() { sed -E 's#^docker\.io/(library/)?##; s#:[^:/@]+@#@#'; }

# up to the end of this second: an event in the current second would be left out
pulls=$(docker events --since 1 --until "$(($(date +%s) + 1))" --filter type=image --filter event=pull --format '{{.Actor.ID}}' | plain)
known=$(printf '%s\n' "$@" | plain)
echo "Images this job fetched:"
printf '%s\n' "$pulls" | sort | uniq -c

# The daemon keeps its last 256 events only. The images of pull-image.sh came first: if they are listed, nothing is lost.
while read -r image; do
  if ! grep -qxF -- "$image" <<< "$pulls"; then
    echo "::error::$image was fetched in this job, but Docker's events don't list it, so they can't show what else was" >&2
    exit 1
  fi
done <<< "$known"

# Docker Hub's names have no registry in front: the part before the first / has no dot and no port, or there is no /
hub=$(grep -vE '^[^/]*[.:][^/]*/|^localhost/' <<< "$pulls" | grep -vxF -- "$known" | sort -u || true)
if [ -n "$hub" ]; then
  echo "::error::fetched from Docker Hub, which can refuse any job (#3202): $(tr '\n' ' ' <<< "$hub")" >&2
  echo "Fetch it with tools/ci/pull-image.sh before the tests, and give it the name they use with docker tag." >&2
  exit 1
fi
