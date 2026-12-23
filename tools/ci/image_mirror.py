#!/usr/bin/env python3
"""Nightly check of the CI images pulled from the ECR Public mirror instead of Docker Hub (#2257).

Required checks pull postgres, mysql and the temurin images from ``public.ecr.aws/docker/library/``, pinned by
digest, so a Docker Hub outage cannot turn them red. This script finds every such pin in the repository and, for
each one, asks both registries for the digest of the same tag today:

* ``behind``: the mirror serves a different digest than Docker Hub for the tag (the mirror lags);
* ``stale``: our pin differs from Docker Hub's current digest (a newer patch image exists; update the pin in a PR).

It prints one line per image and exits 1, so the scheduled run fails visibly, when the mirror is behind or when the
**runtime base** of the published web image (the last ``FROM`` of ``web/Dockerfile``) is stale (#2284): a digest pin
never moves, so JRE security patches reach the published image only when someone bumps that pin. Other stale pins
(the build stage, the test databases) are only listed. It is not a required check: it reads Docker Hub, which is
the point. The web release checklist (docs/developer/web-release.md) asks for no stale runtime base before a tag.

Usage: ``python3 tools/ci/image_mirror.py`` from the repository root. ``find_pins``, ``runtime_bases`` and
``verdict`` are tested in test_image_mirror.py.
"""
import json
import re
import sys
import urllib.request
from pathlib import Path

MIRROR = "public.ecr.aws/docker/library/"
FILES = (".github/workflows/*.yml", "web/Dockerfile")
RUNTIME_DOCKERFILE = "web/Dockerfile"
_PIN = re.compile(re.escape(MIRROR) + r"([a-z0-9._-]+):([A-Za-z0-9._-]+)@(sha256:[0-9a-f]{64})")
ACCEPT = ("application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, "
          "application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.v2+json")


def find_pins(texts):
    """Sorted unique (image, tag, digest) of every mirror pin in ``texts`` (an iterable of file contents)."""
    return sorted({m.groups() for t in texts for m in _PIN.finditer(t)})


def runtime_bases(dockerfile):
    """(image, tag) pairs of the mirror pins in the last ``FROM`` of a Dockerfile: the base the published image ships.
    A ``FROM $NAME`` counts as the default of ``ARG NAME=`` (#2376)."""
    lines = dockerfile.splitlines()
    froms = [line for line in lines if line.strip().upper().startswith("FROM ")]
    args = dict(re.match(r"ARG (\w+)=(.*)", line).groups() for line in lines if re.match(r"ARG \w+=", line))
    froms = [re.sub(r"\$\{?(\w+)\}?", lambda m: args.get(m.group(1), m.group(0)), line) for line in froms]
    return {(i, t) for i, t, _ in find_pins(froms[-1:])}


def verdict(pinned, ecr, hub, runtime):
    """State of one pin and whether it fails the run.

    ``behind``: the mirror serves another digest than Docker Hub (fails). ``stale``: Docker Hub has a newer digest
    than our pin; it fails only for a runtime base (#2284), where the published image would miss security patches.
    """
    if ecr != hub:
        return "behind", True
    if pinned != hub:
        return ("stale-runtime", True) if runtime else ("stale", False)
    return "ok", False


def _get(url, headers=None, head=False):
    req = urllib.request.Request(url, headers=headers or {}, method="HEAD" if head else "GET")
    with urllib.request.urlopen(req, timeout=30) as r:
        return r.headers, (b"" if head else r.read())


def digest(registry, image, tag):
    """The digest a registry serves for library/<image>:<tag> ("ecr" or "hub")."""
    if registry == "ecr":
        token = json.loads(_get("https://public.ecr.aws/token/")[1])["token"]
        url = "https://public.ecr.aws/v2/docker/library/%s/manifests/%s" % (image, tag)
    else:
        token = json.loads(_get("https://auth.docker.io/token?service=registry.docker.io&scope=repository:library/%s:pull"
                                % image)[1])["token"]
        url = "https://registry-1.docker.io/v2/library/%s/manifests/%s" % (image, tag)
    headers, _ = _get(url, {"Authorization": "Bearer " + token, "Accept": ACCEPT}, head=True)
    return headers.get("Docker-Content-Digest")


def main(root="."):
    texts = [p.read_text() for pattern in FILES for p in sorted(Path(root).glob(pattern))]
    runtime = runtime_bases((Path(root) / RUNTIME_DOCKERFILE).read_text())
    failed = False
    for image, tag, pinned in find_pins(texts):
        try:
            ecr, hub = digest("ecr", image, tag), digest("hub", image, tag)
        except Exception as e:  # a registry is down: say so, fail the run
            print("ERROR  %s:%s: %s" % (image, tag, e))
            failed = True
            continue
        state, fails = verdict(pinned, ecr, hub, (image, tag) in runtime)
        failed |= fails
        print("%-13s %s:%s pinned %s, mirror %s, Docker Hub %s" % (state, image, tag, pinned[:19], (ecr or "?")[:19],
                                                                   (hub or "?")[:19]))
    if failed:
        print("FAILED: a mirror is behind Docker Hub, or the web image's runtime base pin is stale: bump its digest "
              "in web/Dockerfile (#2284).")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
