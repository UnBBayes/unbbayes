#!/usr/bin/env python3
"""Nightly check of the CI images pulled from the ECR Public mirror instead of Docker Hub (#2257).

Required checks pull postgres, mysql and the temurin images from ``public.ecr.aws/docker/library/``, pinned by
digest, so a Docker Hub outage cannot turn them red. This script finds every such pin in the repository and, for
each one, asks both registries for the digest of the same tag today:

* ``behind``: the mirror serves a different digest than Docker Hub for the tag (the mirror lags);
* ``stale``: our pin differs from Docker Hub's current digest (a newer patch image exists; update the pin in a PR).

It prints one line per image and exits 1 when the mirror is behind, so the scheduled run fails visibly. A stale pin
is only reported. It is not a required check: it reads Docker Hub, which is the point.

Usage: ``python3 tools/ci/image_mirror.py`` from the repository root. ``find_pins`` is tested in test_image_mirror.py.
"""
import json
import re
import sys
import urllib.request
from pathlib import Path

MIRROR = "public.ecr.aws/docker/library/"
FILES = (".github/workflows/*.yml", "web/Dockerfile")
_PIN = re.compile(re.escape(MIRROR) + r"([a-z0-9._-]+):([A-Za-z0-9._-]+)@(sha256:[0-9a-f]{64})")
ACCEPT = ("application/vnd.oci.image.index.v1+json, application/vnd.docker.distribution.manifest.list.v2+json, "
          "application/vnd.oci.image.manifest.v1+json, application/vnd.docker.distribution.manifest.v2+json")


def find_pins(texts):
    """Sorted unique (image, tag, digest) of every mirror pin in ``texts`` (an iterable of file contents)."""
    return sorted({m.groups() for t in texts for m in _PIN.finditer(t)})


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
    behind = False
    for image, tag, pinned in find_pins(texts):
        try:
            ecr, hub = digest("ecr", image, tag), digest("hub", image, tag)
        except Exception as e:  # a registry is down: say so, fail the run
            print("ERROR  %s:%s: %s" % (image, tag, e))
            behind = True
            continue
        state = "behind" if ecr != hub else ("stale" if pinned != hub else "ok")
        behind |= state == "behind"
        print("%-6s %s:%s pinned %s, mirror %s, Docker Hub %s" % (state, image, tag, pinned[:19], (ecr or "?")[:19],
                                                                   (hub or "?")[:19]))
    return 1 if behind else 0


if __name__ == "__main__":
    sys.exit(main())
