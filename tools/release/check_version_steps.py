#!/usr/bin/env python3
"""Each next version in versions.txt is one versioning.md §4 step from what was last released (#2073).

``tools/release/versions.txt`` gives the next version of every component. versioning.md §4: a component's next
release raises its own minor (and resets the patch) for a feature, or only the patch for fixes, from the number it
last shipped. #2064 went wrong without anyone noticing: three sampling plug-ins had next versions in an old running
count (Monte Carlo 1.1.3 -> 1.2.3), two steps from what core v4.49.0 shipped. ``tools/checks/test_version_steps.py``
(#2067) only checks lines whose comment names their base, and trusts that comment; this check reads the releases.

**What counts as released.** For each component, the highest of:

- its line in ``versions.txt`` at the last final core tag ``v<x.y.z>``: the numbers that release shipped;
- its version in a ``pom.xml`` that is final (not a SNAPSHOT) at that tag or at a final tag made after it, such as
  ``learning-v1.15.0`` or ``plugins-v4.49.0-p1``: a release commit gives each module it releases a final version
  (a release on its own, as Learning 1.15.0 after core 4.49.0);
- its version in a ``pom.xml`` that is final on a cut release branch, ``release/<x.y.z>`` or
  ``release/<component>-<x.y.z>``, tagged or not (#2849). From the cut on, the branch owns that version, so main can
  take the next one before the tag. The list of branches is ``set_versions.cut_branches``, the one
  ``--check-frozen-pr`` freezes notes with. A ``-SNAPSHOT`` pom there doesn't count.

**A release abandoned after its cut needs its branch deleted**: until then its version counts as released here, and
main can't take that number back or go on from the one before.

**The rule.** A next version equal to the released one is fine (nothing new yet, or a release pending such as
incrementalJT 1.0.5 on Maven Central, #2060). Otherwise it must be exactly one step up: ``x.y.(z+1)``, ``x.(y+1).0``
or ``(x+1).0.0``. A skip (1.1.3 -> 1.2.3) or a step back fails. A component with no released number is new: not
checked. Lines whose version is not ``x.y.z`` (``@core``) are not checked.

    python3 tools/release/check_version_steps.py              # from anywhere in a checkout with the tags fetched

**On a core release branch** (``--target release/4.51.0``), a plug-in may also be at an older released number: the
branch carries the plug-ins published when it was cut, and one may be released again before the core is (#2856). The
number must be one that was really released, the core's own line gets no such exception, and each case is printed. The core's line is compared with the releases of its own
line of versions and older ones: on ``release/4.51.1``, a 4.52.0 that is cut or released already doesn't count (#3290).

Needs the release tags and ``release/*`` branches locally; CI fetches them at depth 1 (``checks.yml``, step ``version-steps``). Exits 1 with
one line per wrong component, 0 otherwise. Only the standard library.
"""

from __future__ import annotations

import argparse
import functools
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import set_versions  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
VERSIONS = "tools/release/versions.txt"
SEMVER = re.compile(r"^(\d+)\.(\d+)\.(\d+)$")
#: a final core tag: v4.49.0, never v4.49.0-rc1 or v4.46.66-alpha1
CORE_TAG = re.compile(r"^v(\d+\.\d+\.\d+)$")
#: a final tag of anything: <prefix->v<x.y.z>, optionally -p<n> (the plug-ins team) or .<n> (docs); no rc, alpha, beta
FINAL_TAG = re.compile(r"^(?:[a-z][a-z0-9-]*-)?v\d+\.\d+\.\d+(?:-p\d+|\.\d+)?$")


def core_line(ref: str | None) -> tuple[int, int, int] | None:
    """The version of the core release branch or tag ``ref``, ``release/4.51.1`` -> ``(4, 51, 1)``; None anywhere else."""
    if not set_versions.is_core_release(ref):
        return None
    return parse(re.search(r"(\d+\.\d+\.\d+)$", ref)[1])


def parse(version: str) -> tuple[int, int, int] | None:
    """``"1.2.3"`` -> ``(1, 2, 3)``; anything else (a SNAPSHOT, ``@core``, four parts) -> None."""
    m = SEMVER.match(version)
    return (int(m[1]), int(m[2]), int(m[3])) if m else None


def one_step(released: tuple[int, int, int], nxt: tuple[int, int, int]) -> bool:
    """True if ``nxt`` is the released version itself or exactly one §4 step above it."""
    x, y, z = released
    return nxt in {released, (x, y, z + 1), (x, y + 1, 0), (x + 1, 0, 0)}


def read_versions(text: str) -> dict[str, str]:
    """The components of a versions.txt and their next versions (the first two fields of each entry line)."""
    out = {}
    for line in text.splitlines():
        line = line.split("#", 1)[0].strip()
        if line:
            name, version = line.split()[:2]
            out[name] = version
    return out


def wrong_steps(current: dict[str, str], released: dict[str, tuple[int, int, int]]) -> list[str]:
    """One message per component of ``current`` whose next version is not one step from ``released``."""
    bad = []
    for name, version in current.items():
        nxt = parse(version)
        base = released.get(name)
        if nxt is None or base is None or one_step(base, nxt):
            continue
        b = ".".join(map(str, base))
        x, y, z = base
        bad.append(f"{name}: next {version}, but it last shipped {b}; one §4 step gives {x}.{y}.{z + 1} (fixes) "
                   f"or {x}.{y + 1}.0 (a feature)" + (" (a step back)" if nxt < base else ""))
    return bad


def merge_released(*sources: dict[str, str]) -> dict[str, tuple[int, int, int]]:
    """The highest x.y.z each component has across ``sources`` (name -> version); other versions are ignored."""
    best: dict[str, tuple[int, int, int]] = {}
    for src in sources:
        for name, version in src.items():
            v = parse(version)
            if v is not None and (name not in best or v > best[name]):
                best[name] = v
    return best


def released_core(sources: list[dict[str, str]], tags: list[str], line: tuple[int, int, int]) -> tuple[int, int, int] | None:
    """The highest core version of ``sources`` and of the core ``tags`` that is not above ``line``: what a patch of an older line follows, when a
    newer core is cut or released already (#3290). None if there is none. The tags are needed because ``sources`` starts
    at the newest core tag."""
    found = [parse(source.get(set_versions.CORE, "")) for source in sources] + [parse(tag[1:]) for tag in tags]
    return max((v for v in found if v is not None and v <= line), default=None)


def carried_versions(current: dict[str, str], released: dict[str, tuple[int, int, int]],
                     sources: list[dict[str, str]]) -> dict[str, str]:
    """The plug-ins of ``current`` at an older version than ``released`` that one of ``sources`` did release: what a
    core release branch may carry (#2856). Never the core itself."""
    out = {}
    for name, version in current.items():
        nxt = parse(version)
        if (name != set_versions.CORE and nxt is not None and name in released and nxt < released[name]
                and any(source.get(name) == version for source in sources)):
            out[name] = version
    return out


# ---- git ---------------------------------------------------------------------------------------------------------

def git(*args: str) -> str:
    return subprocess.run(["git", "-C", str(ROOT), *args], check=True, capture_output=True, text=True).stdout


def core_tags() -> list[str]:
    """Every final core tag, in no particular order."""
    return [t for t in git("tag", "--list", "v*").split() if CORE_TAG.match(t)]


def last_core_tag() -> str | None:
    """The highest final core tag, by version."""
    tags = core_tags()
    return max(tags, key=lambda t: parse(t[1:])) if tags else None


def tags_since(base: str) -> list[str]:
    """Final tags made at or after ``base`` (by tag or commit date: no history needed, so a depth-1 fetch is enough)."""
    stamp = int(git("for-each-ref", "--format=%(creatordate:unix)", f"refs/tags/{base}").strip())
    out = []
    for line in git("for-each-ref", "--format=%(refname:short) %(creatordate:unix)", "refs/tags").splitlines():
        name, when = line.rsplit(" ", 1)
        if FINAL_TAG.match(name) and int(when) >= stamp:
            out.append(name)
    return out


@functools.lru_cache(maxsize=None)
def _final_pom(root: Path, blob: str) -> tuple[str, str] | None:
    """``(artifactId, version)`` of the pom.xml in ``blob`` if its own version is final (no SNAPSHOT, no property), else
    None. Cached by blob: most poms are the same file on many tags and branches, so each is read once."""
    try:
        pom = ET.fromstring(git("cat-file", "blob", blob))
    except (ET.ParseError, subprocess.CalledProcessError):
        return None
    ns = pom.tag[: pom.tag.index("}") + 1] if pom.tag.startswith("{") else ""
    art = (pom.findtext(ns + "artifactId") or "").strip()
    ver = (pom.findtext(ns + "version") or "").strip()
    return (art, ver) if art and parse(ver) else None


def final_pom_versions(ref: str) -> dict[str, str]:
    """artifactId -> version of every pom.xml at ``ref`` (a tag or a branch) whose own version is final."""
    out = {}
    for line in git("ls-tree", "-r", ref).splitlines():
        meta, path = line.split("\t", 1)
        if path.endswith("pom.xml") and "/src/" not in path and "mvn_lib" not in path and "/target/" not in path:
            found = _final_pom(ROOT, meta.split()[2])
            if found:
                out[found[0]] = found[1]
    return out


def released_sources() -> tuple[str, list[dict[str, str]]]:
    """The last core tag, and the versions each tag and cut branch released (see the module docstring)."""
    base = last_core_tag()
    if base is None:
        raise SystemExit("check_version_steps: no final core tag v<x.y.z> here; fetch the tags first")
    sources = [read_versions(git("show", f"{base}:{VERSIONS}"))]
    sources += [final_pom_versions(t) for t in tags_since(base)]
    # a cut branch owns its version from the cut on, before its tag (#2849)
    sources += [final_pom_versions(ref) for ref, _ in set_versions.cut_branches(ROOT)]
    return base, sources


def released_versions() -> tuple[str, dict[str, tuple[int, int, int]]]:
    """The last core tag and every component's released number: the highest among ``released_sources``."""
    base, sources = released_sources()
    return base, merge_released(*sources)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--target", default=None, help="the branch a pull request targets; on a core release branch "
                                                       "(release/x.y.z) a plug-in may be at an older released version (#2856)")
    args = parser.parse_args(argv or [])
    base, sources = released_sources()
    released = merge_released(*sources)
    line_version = core_line(args.target)
    if line_version is not None:
        older = released_core(sources, core_tags(), line_version)
        if older is not None:
            released[set_versions.CORE] = older
    current = read_versions((ROOT / VERSIONS).read_text(encoding="utf-8"))
    carried = carried_versions(current, released, sources) if set_versions.is_core_release(args.target) else {}
    for name, version in carried.items():
        print(f"note: {name}: this core release carries {version}; {'.'.join(map(str, released[name]))} is newer (#2856)")
    bad = wrong_steps({n: v for n, v in current.items() if n not in carried}, released)
    for line in bad:
        print(f"::error file={VERSIONS}::{line}")
    print(f"version-steps: {len(current)} components against {base}, the final tags since and the cut release branches; "
          f"{'all one step or unchanged' if not bad else f'{len(bad)} wrong'}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
