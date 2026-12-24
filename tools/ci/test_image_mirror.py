"""Tests for image_mirror.py (#2257). Run: python3 -m unittest discover tools/ci"""
import unittest
from pathlib import Path

import image_mirror

ROOT = Path(__file__).resolve().parents[2]
D = "sha256:" + "a" * 64


class FindPinsTest(unittest.TestCase):
    def test_finds_mirror_pins_only(self):
        texts = ["image: public.ecr.aws/docker/library/postgres:17-alpine@" + D,
                 "FROM --platform=$BUILDPLATFORM public.ecr.aws/docker/library/maven:3.9-eclipse-temurin-21@" + D + " AS b",
                 "image: mysql:8.4", "image: public.ecr.aws/docker/library/postgres:17-alpine@" + D]
        self.assertEqual([("maven", "3.9-eclipse-temurin-21", D), ("postgres", "17-alpine", D)],
                         image_mirror.find_pins(texts))

    def test_required_checks_pull_nothing_from_docker_hub(self):
        """#2257: every image in the workflows and web/Dockerfile is the mirror's, pinned, or a local build."""
        bare = []
        for pattern in image_mirror.FILES:
            for p in sorted(ROOT.glob(pattern)):
                for n, line in enumerate(p.read_text().splitlines(), 1):
                    s = line.strip()
                    if s.startswith("#"):
                        continue
                    ref = None
                    if s.startswith("image:"):
                        ref = s.split(":", 1)[1].strip()
                    elif s.startswith("FROM "):
                        ref = [w for w in s.split()[1:] if not w.startswith("--")][0]
                    elif s.startswith("ARG ") and "_BASE=" in s:      # what a FROM $..._BASE pulls (#2376)
                        ref = s.split("=", 1)[1]
                    if ref and not ref.startswith(("public.ecr.aws/", "ghcr.io/", "$", "${")) and "@sha256:" not in ref:
                        bare.append("%s:%d %s" % (p.relative_to(ROOT), n, ref))
        self.assertEqual([], bare)
        pins = image_mirror.find_pins(p.read_text() for pattern in image_mirror.FILES for p in ROOT.glob(pattern))
        self.assertEqual({"postgres", "mysql", "maven", "eclipse-temurin"}, {i for i, _, _ in pins})


class RuntimeBaseTest(unittest.TestCase):
    """#2284: a stale pin on the published web image's runtime base fails the nightly run; others are listed."""
    OLD, NEW = "sha256:" + "1" * 64, "sha256:" + "2" * 64

    def test_runtime_base_is_the_last_from(self):
        dockerfile = ("FROM --platform=$BUILDPLATFORM public.ecr.aws/docker/library/maven:3.9-eclipse-temurin-21@" + D
                      + " AS build\nRUN mvn package\nFROM public.ecr.aws/docker/library/eclipse-temurin:21-jre@" + D
                      + "\nCOPY --from=build /x /x\n")
        self.assertEqual({("eclipse-temurin", "21-jre")}, image_mirror.runtime_bases(dockerfile))

    def test_a_base_given_as_a_build_argument_is_read_from_its_default(self):
        dockerfile = ("ARG BUILD_BASE=public.ecr.aws/docker/library/maven:3.9@" + D + "\nARG RUNTIME_BASE=public.ecr.aws/docker/library/"
                      "eclipse-temurin:21-jre@" + D + "\nFROM $BUILD_BASE AS build\nFROM %s\n")
        for name in ("$RUNTIME_BASE", "${RUNTIME_BASE}"):
            self.assertEqual({("eclipse-temurin", "21-jre")}, image_mirror.runtime_bases(dockerfile % name))

    def test_repository_runtime_base_is_the_jre(self):
        text = (ROOT / image_mirror.RUNTIME_DOCKERFILE).read_text()
        self.assertEqual({("eclipse-temurin", "21-jre")}, image_mirror.runtime_bases(text))

    def test_stale_runtime_base_fails(self):
        self.assertEqual(("stale-runtime", True), image_mirror.verdict(self.OLD, self.NEW, self.NEW, runtime=True))

    def test_stale_build_image_is_only_listed(self):
        self.assertEqual(("stale", False), image_mirror.verdict(self.OLD, self.NEW, self.NEW, runtime=False))

    def test_mirror_behind_fails_either_way(self):
        for runtime in (True, False):
            self.assertEqual(("behind", True), image_mirror.verdict(self.NEW, self.OLD, self.NEW, runtime))

    def test_current_pin_is_ok(self):
        self.assertEqual(("ok", False), image_mirror.verdict(self.NEW, self.NEW, self.NEW, runtime=True))


if __name__ == "__main__":
    unittest.main()
