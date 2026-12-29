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
  ``release/<component>-<x.y.z>`` or ``release/plugins-<x.y.z>-p<n>``, tagged or not (#2849). From the cut on, the branch owns that version, so main can
  take the next one before the tag. The list of branches is ``set_versions.cut_branches``, the one
  ``--check-frozen-pr`` freezes notes with. A ``-SNAPSHOT`` pom there doesn't count.

**A release abandoned after its cut needs its branch deleted**: until then its version counts as released here, and
main can't take that number back or go on from the one before.

**The rule.** A next version equal to the released one is fine (nothing new yet, or a release pending such as
incrementalJT 1.0.5 on Maven Central, #2060). Otherwise it must be exactly one step up: ``x.y.(z+1)``, ``x.(y+1).0``
or ``(x+1).0.0``. A skip (1.1.3 -> 1.2.3) or a step back fails. A component with no released number is new: not
checked. Lines whose version is not ``x.y.z`` (``@core``) are not checked.

**Whose problem it is.** Cutting a release branch can make a number on main wrong without any change there: the branch owns 1.0.9
from the cut on, and main still says 1.0.8. With ``--base <commit>`` a wrong number that this commit has too is a warning, not an
error, so that it stops only the pull request that changes the number (#4110: MLN 1.0.9 stopped the whole merge queue). The run
on main itself has no ``--base`` and stays red until main takes the number over.

    python3 tools/release/check_version_steps.py              # from anywhere in a checkout with the tags fetched
    python3 tools/release/check_version_steps.py --branch release/web-1.1.0   # a product's release branch (also read from GitHub's base/ref env)
    python3 tools/release/check_version_steps.py --root <checkout>   # another tree than this script's (#3279)

**Product release branches.** A branch ``release/<product>-<version>`` (``release/web-1.1.0``) is cut for one product and
can predate the core release that came after it, so its versions.txt looks like a step back for every component that
is not the product's own (#2526). On such a branch only the product's own components are checked: ``web``, ``mcp``,
``python``, ``docs`` and ``rest`` have none in versions.txt (nothing to check), ``learning`` has ``unbbayes.learning*`` without MEBN Learning,
``mebn`` has ``unbbayes.prs.mebn`` alone (a patch such as ``release/mebn-1.23.2``, #3242),
``mebn-learning`` has ``unbbayes.learning.mebn`` alone (#3279),
``plugins`` has every plug-in (everything but core). A branch that is not of that form (``release/4.50.0``, a pull
request into main) and a product not listed here get the full check. The branch is the pull request's base branch or the pushed one,
never the pull request's head (a forward merge from the product branch into main gets the full check).

**Core release branches.** On ``release/<x.y.z>``, in a pull request into it and on its tag, every component is checked,
but a plug-in may also be at an older released number: the branch carries the plug-ins published when it was cut, and
one may be released again before the core is (#2856). The number must be one that was really released, the core's own
line gets no such exception, and each case is printed. The core's line is compared with the releases of its own line of
versions and older ones: on ``release/4.51.1``, a 4.52.0 that is cut or released already doesn't count (#3290).

**Plug-ins release branches.** On ``release/plugins-<x.y.z>-p<n>``, in a pull request into it and on its tag
``plugins-v<x.y.z>-p<n>``, a component that another product releases from its own branches may be at an older released number
too: the plug-ins team doesn't ship MEBN or Learning, so their lines only say what the branch was cut with (#3232). Which
components those are comes from ``PRODUCT_COMPONENTS``. The number must be one that was really released, and each case is
printed. So may a plug-in whose line is still the one of the core tag that the branch is named after, ``v<x.y.z>``: this release
didn't raise it, so it doesn't ship it, and another plug-ins release may have cut a newer one meanwhile (#4274). Every other
plug-in keeps the full check.

Needs the release tags and ``release/*`` branches locally; CI fetches them at depth 1 (``release_checks.py pull-request``). Exits 1 with
one line per wrong component, 0 otherwise. Only the standard library.
"""

from __future__ import annotations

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


#: release/<product>-<version>: the product is one or more lower-case words with dashes between them (web, mebn-learning), then a
#: dash and a version that starts with a digit
PRODUCT_BRANCH = re.compile(r"^release/([a-z][a-z0-9]*(?:-[a-z][a-z0-9]*)*)-\d")
#: a plug-ins release branch or its tag: release/plugins-4.50.0-p4, plugins-v4.50.0-p4; not a helper branch (-commit)
PLUGINS_RELEASE = re.compile(r"^(?:release/plugins-|(?:refs/tags/)?plugins-v)(\d+\.\d+\.\d+)(?:-p\d+)?$")
#: product -> predicate on a versions.txt component name; a product not in this table is checked in full (fail safe)
PRODUCT_COMPONENTS = {
    "web": lambda name: False,
    "mcp": lambda name: False,
    "python": lambda name: False,
    "docs": lambda name: False,
    "rest": lambda name: False,
    "learning": lambda name: name.startswith("unbbayes.learning") and name != "unbbayes.learning.mebn",  # that one is mebn-learning's
    "mebn": lambda name: name == "unbbayes.prs.mebn",
    "mebn-learning": lambda name: name == "unbbayes.learning.mebn",
    "plugins": lambda name: name not in ("unbbayes", "unbbayes.modules"),
}


def branch_scope(branches) -> "callable | None":
    """The predicate that keeps a product's own components, from the first of ``branches`` that is a product release branch; None means check everything."""
    for b in branches:
        m = PRODUCT_BRANCH.match(b or "")
        if m and m[1] in PRODUCT_COMPONENTS:
            return PRODUCT_COMPONENTS[m[1]]
    return None


def run_branches(argv, env) -> list[str]:
    """The branches this run may be about, the first that is not empty being the one: ``--branch``, then the pull request's base branch, then the pushed
    branch or tag. Never the pull request's head branch."""
    named = [argv[i + 1] for i, a in enumerate(argv) if a == "--branch" and i + 1 < len(argv)]
    return [b for b in named + [env.get(k, "") for k in ("GITHUB_BASE_REF", "GITHUB_REF_NAME")] if b]


def tag_branch(ref) -> str:
    """The release branch that a product's tag is named like: ``refs/tags/mebn-v1.23.3`` -> ``release/mebn-1.23.3``. A
    branch, or a tag of another form, comes back without ``refs/heads/`` or ``refs/tags/``."""
    name = re.sub(r"^refs/(?:heads|tags)/", "", ref or "")
    m = re.match(r"([a-z][a-z0-9]*(?:-[a-z][a-z0-9]*)*)-v(\d.*)$", name)
    return f"release/{m[1]}-{m[2]}" if m else name


def carries_plugins(argv, env) -> bool:
    """True when this run is about a core release branch or tag, which may carry an older released plug-in (#2856)."""
    return set_versions.is_core_release(next(iter(run_branches(argv, env)), None))


def released_elsewhere(name: str) -> bool:
    """True for a component that a product other than the plug-ins team releases from its own branches: MEBN, Learning."""
    return any(keep(name) for product, keep in PRODUCT_COMPONENTS.items() if product != "plugins")


def at_core_tag(version: str) -> dict[str, str]:
    """The lines of ``versions.txt`` at the core tag ``v<version>``; none when that tag isn't here."""
    return read_versions(git("show", f"v{version}:{VERSIONS}")) if f"v{version}" in core_tags() else {}


def may_carry(argv, env, current) -> "callable":
    """The predicate for the components that may be at an older released number in this run: every plug-in on a core
    release (#2856); on a plug-ins release those of another product (#3232) and those that ``current`` has as the core
    tag of that release does (#4274); none anywhere else."""
    if carries_plugins(argv, env):
        return lambda name: name != set_versions.CORE
    plugins = PLUGINS_RELEASE.match(next(iter(run_branches(argv, env)), ""))
    if plugins:
        cut_with = at_core_tag(plugins[1])
        return lambda name: released_elsewhere(name) or (name in current and cut_with.get(name) == current[name])
    return lambda name: False


def core_line(argv, env) -> tuple[int, int, int] | None:
    """The version of the core release branch or tag this run is about, ``release/4.51.1`` -> ``(4, 51, 1)``; None
    anywhere else."""
    ref = next(iter(run_branches(argv, env)), None)
    if not set_versions.is_core_release(ref):
        return None
    return parse(re.search(r"(\d+\.\d+\.\d+)$", ref)[1])


def scope_from(argv, env) -> "callable | None":
    """The scope of this run: from ``--branch``, then the pull request's base branch, then the pushed branch. Never the pull request's head branch: a forward
    merge from release/web-1.1.0 into main has that head, and must still get core's full check (Uber TL on #2527)."""
    return branch_scope(run_branches(argv, env))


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


def split_by_base(bad: list[str], current: dict[str, str], at_base: dict[str, str]) -> tuple[list[str], list[str]]:
    """The messages of ``wrong_steps``: those of numbers changed since the base, and those of numbers that the base has too."""
    old = [line for line in bad if (name := line.split(":", 1)[0]) in at_base and at_base[name] == current[name]]
    return [line for line in bad if line not in old], old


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
    release branch may carry, if ``may_carry`` allows the component there. Never the core itself."""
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


def main(argv=None) -> int:
    global ROOT
    import os
    argv = sys.argv[1:] if argv is None else argv
    if "--root" in argv[:-1]:
        ROOT = Path(argv[argv.index("--root") + 1]).resolve()
    scope = scope_from(argv, os.environ)
    base, sources = released_sources()
    released = merge_released(*sources)
    line_version = core_line(argv, os.environ)
    if line_version is not None:
        older = released_core(sources, core_tags(), line_version)
        if older is not None:
            released[set_versions.CORE] = older
    current = read_versions((ROOT / VERSIONS).read_text(encoding="utf-8"))
    if scope is not None:
        current = {n: v for n, v in current.items() if scope(n)}
    allowed = may_carry(argv, os.environ, current)
    carried = {n: v for n, v in carried_versions(current, released, sources).items() if allowed(n)}
    core = carries_plugins(argv, os.environ)
    for name, version in carried.items():
        kind, issue = ("core", "#2856") if core else ("plug-ins", "#3232" if released_elsewhere(name) else "#4274")
        print(f"note: {name}: this {kind} release carries {version}; {'.'.join(map(str, released[name]))} is newer ({issue})")
    bad, old = wrong_steps({n: v for n, v in current.items() if n not in carried}, released), []
    if "--base" in argv[:-1]:
        bad, old = split_by_base(bad, current, read_versions(git("show", f"{argv[argv.index('--base') + 1]}:{VERSIONS}")))
    for line in old:
        print(f"::warning file={VERSIONS}::{line}. It is so on the base branch already, not by this change: main has to take it over")
    for line in bad:
        print(f"::error file={VERSIONS}::{line}")
    print(f"version-steps: {len(current)} components{' of the release branch product' if scope is not None else ''} against {base}, the final tags since and the cut release branches; "
          f"{'all one step or unchanged' if not bad + old else f'{len(bad)} wrong, {len(old)} wrong on the base already'}")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
