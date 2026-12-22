#!/usr/bin/env bash
# Pulls a pinned CI image, trying registries in turn (#2501): the ECR Public mirror first, then Google's mirror of
# Docker Hub's official images, then Docker Hub itself. Each registry limits anonymous pulls per runner address and
# answers "Data limit exceeded" when a busy day uses it up; the same digest is served by all three, so any works.
# Usage: pull-image.sh public.ecr.aws/docker/library/<name>:<tag>@sha256:<digest>   (prints the image that worked)
set -u
pin="${1:?usage: pull-image.sh public.ecr.aws/docker/library/<name>:<tag>@sha256:<digest>}"
case "$pin" in
  public.ecr.aws/docker/library/*) rest="${pin#public.ecr.aws/docker/library/}" ;;
  *) echo "not an ECR Public library pin: $pin" >&2; exit 2 ;;
esac
for prefix in public.ecr.aws/docker/library mirror.gcr.io/library docker.io/library; do
  for attempt in 1 2 3; do
    if docker pull --quiet "$prefix/$rest" >/dev/null 2>&1; then
      echo "$prefix/$rest"
      exit 0
    fi
    echo "pull of $prefix/$rest failed (attempt $attempt)" >&2
    sleep $((attempt * 5))
  done
done
echo "no registry served $rest" >&2
exit 1
