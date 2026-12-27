#!/usr/bin/env python3
"""Build the Java bridge jar of mebn-learning: one shaded jar with the export and query entry points (#2100).

    python3 bridge/build_bridge.py --version 0.2.0 [--core-release 4.50.0] [--out DIR] [--core-zip F --sums F] [--mebn-zip F --mebn-sums F]

What goes in, and why nothing unreleased does (Uber TL ruling on #2100):
  * the module's own classes (modules/unbbayes.learning.mebn/src/main/java, compiled here with javac --release 8);
  * the MEBN plug-in jar and its lib/ from the ``unbbayes.prs.mebn-<v>-dist.zip`` asset of the plug-in's own release mebn-v<v>
    (MEBN_PLUGIN_VERSION below);
  * the core jar and its lib/ from the released ``unbbayes-<core>.zip`` asset of the core release v<core>.
One exception, for a check and never for a release (#1438): with ``--core-release <version>-SNAPSHOT``, the core and MEBN are the ZIPs that
were just built from the same commit, given with --core-zip and --mebn-zip. While main is on the way to a new major version, no released
core takes the plug-in.
Each asset is checked against its own release's SHA256SUMS.txt before anything is read from them. The result is
``mebn-learning-bridge-<version>.jar`` and ``mebn-learning-bridge-<version>.jar.sha256`` in --out (default ``bridge/out``). Run it from a
checkout of the tag; needs a JDK (javac) and Python 3.11+, no Maven. Without --core-zip/--mebn-zip the assets are downloaded from the
GitHub release.
"""

import argparse
import hashlib
import os
import shutil
import subprocess
import sys
import tempfile
import urllib.request
import zipfile
from pathlib import Path

REPO = "UnBBayes/unbbayes"
# The MEBN plug-in bundled in the bridge jar, from its own release mebn-v<version>. 1.23.0 refuses impossible findings and says which finding is
# missing (#2712); 1.23.1 checks answers in logarithms (#2926), and `compare` gives no answer without that check (#3015);
# 1.25.0 has the table language that the most common value is written in (#3684). The plug-in zip is compiled against the oldest MEBN it accepts instead: build_plugin_zip.py's MEBN_MINIMUM_VERSION.
MEBN_PLUGIN_VERSION = "1.25.0"
MAIN_CLASS = "unbbayes.learning.mebn.Main"
FIXED_TIME = (2026, 1, 1, 0, 0, 0)  # reproducible jar
SIGNATURES = (".SF", ".DSA", ".RSA", ".EC")


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch(url: str, dest: Path) -> None:
    with urllib.request.urlopen(url, timeout=120) as r, dest.open("wb") as f:
        shutil.copyfileobj(r, f)


def expected_sums(sums_text: str) -> dict[str, str]:
    out = {}
    for ln in sums_text.splitlines():
        parts = ln.split()
        if len(parts) == 2:
            out[parts[1].lstrip("*")] = parts[0].lower()
    return out


def checked_asset(name: str, given: str | None, sums: dict[str, str], work: Path, tag: str) -> Path:
    path = Path(given) if given else work / name
    if not given:
        fetch(f"https://github.com/{REPO}/releases/download/{tag}/{name}", path)
    want = sums.get(name)
    if not want:
        raise SystemExit(f"{name}: not listed in the SHA256SUMS.txt of release {tag}")
    got = sha256(path)
    if got != want:
        raise SystemExit(f"{name}: sha256 {got} is not the release's {want}")
    return path


def is_snapshot(core_release: str) -> bool:
    return core_release.endswith("-SNAPSHOT")


def core_and_mebn(args: argparse.Namespace, mebn_version: str, work: Path) -> tuple[Path, Path, str]:
    """The ZIPs of the core and of MEBN, and what to call them in the output. Of a release, each is checked against its SHA256SUMS.txt; a
    SNAPSHOT core has none, so both have to be given, built from this commit."""
    if is_snapshot(args.core_release):
        if not args.core_zip or not args.mebn_zip:
            raise SystemExit(
                f"core {args.core_release} is not released: give --core-zip and --mebn-zip, built from this commit"
            )
        core_zip, mebn_zip = Path(args.core_zip), Path(args.mebn_zip)
        return (
            core_zip,
            mebn_zip,
            f"NOT FOR A RELEASE, built from this commit: core {core_zip.name}, mebn {mebn_zip.name}",
        )
    tag, mebn_tag = f"v{args.core_release}", f"mebn-v{mebn_version}"
    sums = release_sums(tag, args.sums, work / "core-SHA256SUMS.txt")
    mebn_sums = release_sums(mebn_tag, args.mebn_sums, work / "mebn-SHA256SUMS.txt")
    core_zip = checked_asset(f"unbbayes-{args.core_release}.zip", args.core_zip, sums, work, tag)
    mebn_zip = checked_asset(f"unbbayes.prs.mebn-{mebn_version}-dist.zip", args.mebn_zip, mebn_sums, work, mebn_tag)
    return core_zip, mebn_zip, f"core {args.core_release}, mebn {mebn_version}"


def release_sums(tag: str, given: str | None, dest: Path) -> dict[str, str]:
    """The SHA256SUMS.txt of release ``tag`` (or the local copy ``given``): file name to sha256."""
    if given:
        shutil.copy(given, dest)
    else:
        fetch(f"https://github.com/{REPO}/releases/download/{tag}/SHA256SUMS.txt", dest)
    return expected_sums(dest.read_text())


def jars_of(root: Path) -> list[Path]:
    """The plug-in or core jar first, then its lib/ jars in name order."""
    lib = sorted((root / "lib").glob("*.jar")) if (root / "lib").is_dir() else []
    main = sorted(p for p in root.glob("*.jar"))
    return main + lib


def build(args: argparse.Namespace) -> Path:
    here = Path(__file__).resolve().parent
    repo_root = here.parents[2]
    sources = repo_root / "modules" / "unbbayes.learning.mebn" / "src" / "main" / "java"
    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="mebn-bridge-") as tmp:
        work = Path(tmp)
        core_zip, mebn_zip, used = core_and_mebn(args, MEBN_PLUGIN_VERSION, work)
        core_dir, mebn_dir = work / "core", work / "mebn"
        for z, d in ((core_zip, core_dir), (mebn_zip, mebn_dir)):
            with zipfile.ZipFile(z) as zf:
                for m in zf.infolist():  # no path may leave the folder
                    if os.path.isabs(m.filename) or ".." in Path(m.filename).parts:
                        raise SystemExit(f"{z.name}: unsafe member {m.filename}")
                zf.extractall(d)
        core_root = next(p for p in core_dir.iterdir() if p.is_dir())
        mebn_root = next(p for p in mebn_dir.iterdir() if p.is_dir() and p.name.startswith("unbbayes.prs.mebn-"))
        dep_jars = jars_of(mebn_root) + jars_of(core_root)
        classes = work / "classes"
        classes.mkdir()
        java_files = sorted(str(p) for p in sources.rglob("*.java"))
        subprocess.run(
            [
                "javac",
                "--release",
                "8",
                "-encoding",
                "UTF-8",
                "-nowarn",
                "-d",
                str(classes),
                "-cp",
                os.pathsep.join(str(j) for j in dep_jars),
                *java_files,
            ],
            check=True,
        )
        owl = (
            mebn_root / "resources" / "pr-owl" / "pr-owl1-base.owl"
        )  # PrOWLModelUser loads it as a class-loader resource
        (classes / "pr-owl").mkdir()
        shutil.copy(owl, classes / "pr-owl" / "pr-owl1-base.owl")
        jar = out / f"mebn-learning-bridge-{args.version}.jar"
        root_licenses = {}
        for root, entry in ((core_root, "LICENSE.txt"), (mebn_root, "META-INF/licenses/unbbayes.prs.mebn/LICENSE.txt")):
            src_file = next((root / n for n in ("LICENSE.txt", "LICENSE", "license.txt") if (root / n).is_file()), None)
            if src_file is not None:
                root_licenses[entry] = src_file
        if "LICENSE.txt" not in root_licenses:
            raise SystemExit(
                "the core release has no LICENSE.txt at the top of its zip; the bridge jar must carry UnBBayes' licence"
            )
        write_jar(jar, classes, dep_jars, root_licenses)
        missing = missing_licences(jar, dep_jars)
        if missing:
            raise SystemExit("the bridge jar lacks licence or notice files: " + ", ".join(missing))
        digest = sha256(jar)
        (out / (jar.name + ".sha256")).write_text(f"{digest}  {jar.name}\n")
        print(f"{jar} {digest} ({jar.stat().st_size} bytes; {used})")
        return jar


def is_notice(entry: str) -> bool:
    """A licence or notice file kept at the top of META-INF/ by a library (LICENSE, LICENSE.txt, NOTICE, NOTICE.md ...)."""
    parts = entry.split("/")
    return len(parts) == 2 and parts[0] == "META-INF" and parts[1].upper().startswith(("LICENSE", "NOTICE"))


def licence_dir(dep: Path) -> str:
    return f"META-INF/licenses/{dep.stem}/"


def write_jar(jar: Path, classes: Path, dep_jars: list[Path], root_licenses: dict[str, Path] | None = None) -> None:
    """Merges the classes and the dependency jars. A name that two jars share keeps the first, EXCEPT that every jar's own LICENSE and NOTICE
    files are also kept, under META-INF/licenses/<jar>/ (a redistributed jar has to carry the notices of every library in it). ``root_licenses``
    (jar entry name -> file) adds the licence files of the distributions themselves."""
    seen: set[str] = set()
    services: dict[str, list[bytes]] = {}
    manifest = f"Manifest-Version: 1.0\r\nMain-Class: {MAIN_CLASS}\r\nCreated-By: mebn-learning bridge\r\n\r\n".encode()

    def add(zf: zipfile.ZipFile, name: str, data: bytes) -> None:
        zi = zipfile.ZipInfo(name, FIXED_TIME)
        zi.compress_type = zipfile.ZIP_DEFLATED
        zi.external_attr = 0o644 << 16
        zf.writestr(zi, data)

    with zipfile.ZipFile(jar, "w") as zf:
        add(zf, "META-INF/MANIFEST.MF", manifest)
        seen.add("META-INF/MANIFEST.MF")
        for p in sorted(classes.rglob("*")):
            if p.is_file():
                name = p.relative_to(classes).as_posix()
                seen.add(name)
                add(zf, name, p.read_bytes())
        for name, path in sorted((root_licenses or {}).items()):
            seen.add(name)
            add(zf, name, path.read_bytes())
        for dj in dep_jars:
            with zipfile.ZipFile(dj) as src:
                for m in src.infolist():
                    n = m.filename
                    if not m.is_dir() and is_notice(n):
                        add(zf, licence_dir(dj) + n.split("/")[1], src.read(m))
                    if m.is_dir() or n in seen or n.endswith("module-info.class"):
                        continue
                    if n.startswith("META-INF/") and n.endswith(SIGNATURES):
                        continue
                    if n.startswith("META-INF/services/"):
                        services.setdefault(n, []).append(src.read(m))
                        continue
                    seen.add(n)
                    add(zf, n, src.read(m))
        for n, parts in sorted(services.items()):
            add(zf, n, b"\n".join(p.strip() for p in parts) + b"\n")
        listed = sorted(n for n in zf.namelist() if n.startswith("META-INF/licenses/") or n == "LICENSE.txt")
        add(
            zf,
            "META-INF/licenses/README.txt",
            (
                "This jar bundles UnBBayes (its licence is LICENSE.txt at the top of the jar) and the libraries it needs.\n"
                "The licence and notice files of each library are kept apart, one folder per library jar:\n\n"
                + "\n".join(n.removeprefix("META-INF/licenses/") for n in listed)
                + "\n"
            ).encode(),
        )


def missing_licences(jar: Path, dep_jars: list[Path]) -> list[str]:
    """The licence and notice files of the dependency jars (and UnBBayes' own LICENSE.txt) that the merged jar does not hold."""
    with zipfile.ZipFile(jar) as merged:
        have = set(merged.namelist())
    need = ["LICENSE.txt"]
    for dj in dep_jars:
        with zipfile.ZipFile(dj) as src:
            need += [licence_dir(dj) + n.split("/")[1] for n in src.namelist() if not n.endswith("/") and is_notice(n)]
    return sorted(n for n in need if n not in have)


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument(
        "--version",
        required=True,
        help="the mebn-learning version the jar is for (file name, and what setup-java looks for)",
    )
    ap.add_argument(
        "--core-release",
        default="4.50.0",
        help="the released core that provides the core jar; a SNAPSHOT needs --core-zip and --mebn-zip",
    )
    ap.add_argument("--out", default=str(Path(__file__).resolve().parent / "out"))
    ap.add_argument(
        "--core-zip", help="a local copy of the core release asset (still checked against --sums or the release)"
    )
    ap.add_argument("--mebn-zip", help="a local copy of the MEBN plug-in dist asset")
    ap.add_argument("--sums", help="a local copy of the core release's SHA256SUMS.txt (else downloaded)")
    ap.add_argument("--mebn-sums", help="a local copy of the MEBN release's SHA256SUMS.txt (else downloaded)")
    args = ap.parse_args()
    build(args)
    return 0


if __name__ == "__main__":
    sys.exit(main())
