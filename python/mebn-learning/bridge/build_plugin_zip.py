#!/usr/bin/env python3
"""Build the preview plug-in zip of unbbayes.learning.mebn (Tools > MEBN Learning...) from released UnBBayes (#2714, #2582).

    python3 bridge/build_plugin_zip.py [--version 0.2.0] [--core-release 4.53.0] [--out DIR] [--program WHEEL --bridge JAR] [--core-zip F --sums F] [--mebn-zip F --mebn-sums F]
    python3 bridge/build_plugin_zip.py --which-mebn --core-release 5.0.0    # prints "commit" or "release"; the reason goes to stderr

The Uber TL's ruling on #2714: the 0.2.0 zip ships only if it comes from this committed script at the release tag, from the released
core and MEBN plug-in, without Maven, with the plug-in load check passing and its sha256 recorded. What it does:
  * checks ``unbbayes-<core>.zip`` of release v<core> and ``unbbayes.prs.mebn-<mebn>-dist.zip`` of release mebn-v<mebn>, each against its
    release's SHA256SUMS.txt (build_bridge.py's checks); MEBN is the oldest version the plug-in accepts, MEBN_MINIMUM_VERSION, not the one
    in the bridge jar. For a check, never on a tag, a SNAPSHOT core or MEBN built from the same commit do too (build_bridge.py, #1438);
    ``--which-mebn`` builds nothing and says which MEBN the check has to take;
  * compiles modules/unbbayes.learning.mebn/src/main/java with javac --release 8 against their jars;
  * with ``--program`` and ``--bridge``, puts the addresses and the SHA-256 of the mebn-learning wheel and of the bridge jar into the
    module jar (``program.properties``, #3017): the window's *Install* takes those two files from the release and no others. So they
    are built first, and the same files are attached to the release. Without them, the window has no *Install*;
  * writes the module jar under the name the plug-in's plugin.xml gives its library, with fixed timestamps (the same sources give the
    same bytes);
  * packs ``unbbayes.learning.mebn-<version>/`` with plugin.xml, README.txt, RELEASE.txt and that jar into
    ``unbbayes.learning.mebn-<version>-dist.zip``, the layout of the module's dist.xml;
  * installs the zip and the MEBN plug-in into a fresh copy of the released core, and runs the core's PluginLoadCheck there (compiled
    here from src/test/java against the released jars), the check tools/plugin-check/check-plugins.sh runs on every module's zip;
  * writes ``<zip>.sha256``.
Run it from a checkout of the tag; needs a JDK (javac, java) and Python 3.11+, no Maven.
"""

import argparse
import importlib.util
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location(
    "build_bridge", HERE / "build_bridge.py"
)  # by path: python -I leaves HERE off sys.path
build_bridge = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(build_bridge)

PLUGIN_ID = "unbbayes.learning.mebn"
MEBN_MINIMUM_VERSION = (
    "1.26.0"  # the plug-in is compiled against the oldest MEBN it accepts (#2712); plugin.xml says the same
)
FIXED_TIME = build_bridge.FIXED_TIME


def plugin_descriptor(plugin_xml: str) -> tuple[str, str]:
    """The plug-in's version and the path of its one code library, from plugin.xml."""
    m = re.search(r'<plugin\s[^>]*\bid="' + re.escape(PLUGIN_ID) + r'"[^>]*\bversion="([^"]+)"', plugin_xml)
    if not m:
        raise SystemExit(f'plugin.xml: no <plugin id="{PLUGIN_ID}" version=...>')
    libs = re.findall(r'<library\s[^>]*\bpath="([^"]+)"[^>]*\btype="code"', plugin_xml)
    if len(libs) != 1:
        raise SystemExit(f"plugin.xml: expected one code library, found {libs}")
    return m.group(1), libs[0]


def pom_version(pom_xml: str) -> str:
    """The module's own ``<version>``: the first one after its ``<artifactId>`` (the parent's comes before it)."""
    m = re.search(
        r"<artifactId>" + re.escape(PLUGIN_ID) + r"</artifactId>.*?<version>([^<]+)</version>", pom_xml, re.DOTALL
    )
    if not m:
        raise SystemExit(f"pom.xml: no <version> after <artifactId>{PLUGIN_ID}</artifactId>")
    return m.group(1).strip()


def check_release_zip(zip_path: Path, version: str) -> None:
    """A release's plug-in zip holds exactly one ``unbbayes.learning.mebn-<pom version>.jar`` and no ``-SNAPSHOT`` jar, as
    released plug-ins do (the 0.2.0 candidate shipped ``unbbayes.learning.mebn-0.2.0-SNAPSHOT.jar``, #1761)."""
    with zipfile.ZipFile(zip_path) as zf:
        jars = [n for n in zf.namelist() if n.endswith(".jar")]
    snapshots = [n for n in jars if "-SNAPSHOT" in n]
    if snapshots:
        raise SystemExit(f"{zip_path.name} holds a SNAPSHOT jar {snapshots}: set the module's version for the release")
    own = [n for n in jars if n.rsplit("/", 1)[-1].startswith(PLUGIN_ID + "-")]
    want = f"{PLUGIN_ID}-{version}/{PLUGIN_ID}-{version}.jar"
    if own != [want]:
        raise SystemExit(f"{zip_path.name} holds {own}, not exactly [{want}] (the pom's version {version})")


def program_properties(wheel: Path, jar: Path, version: str | None) -> str:
    """What the plug-in's *Install* knows about its two files: the class ``ProgramFile`` reads it. ``version`` is the release's."""
    m = re.fullmatch(r"mebn_learning-([0-9][0-9A-Za-z.]*)-py3-none-any\.whl", wheel.name)
    if m is None:
        raise SystemExit(f"{wheel.name} is not a mebn-learning wheel")
    if version is not None and m[1] != version:
        raise SystemExit(f"{wheel.name} is not the program of the release {version}")
    if jar.name != f"mebn-learning-bridge-{m[1]}.jar":
        raise SystemExit(f"{jar.name} is not the Java part of {wheel.name}")
    release = f"https://github.com/{build_bridge.REPO}/releases/download/mebn-learning-v{m[1]}"
    return (
        f"version={m[1]}\nurl={release}/{wheel.name}\nsha256={build_bridge.sha256(wheel)}\n"
        f"java.url={release}/{jar.name}\njava.sha256={build_bridge.sha256(jar)}\n"
    )


def add(zf: zipfile.ZipFile, name: str, data: bytes) -> None:
    zi = zipfile.ZipInfo(name, FIXED_TIME)
    zi.compress_type = zipfile.ZIP_DEFLATED
    zi.external_attr = 0o644 << 16
    zf.writestr(zi, data)


def write_module_jar(jar: Path, classes: Path, version: str) -> None:
    manifest = (
        f"Manifest-Version: 1.0\r\nImplementation-Title: {PLUGIN_ID}\r\nImplementation-Version: {version}\r\n\r\n"
    )
    with zipfile.ZipFile(jar, "w") as zf:
        add(zf, "META-INF/MANIFEST.MF", manifest.encode())
        for p in sorted(classes.rglob("*")):
            if p.is_file():
                add(zf, p.relative_to(classes).as_posix(), p.read_bytes())


def write_plugin_zip(zip_path: Path, version: str, files: dict[str, Path]) -> None:
    """``files``: name inside the plug-in folder -> file. Everything goes under ``<id>-<version>/``, as dist.xml packs it."""
    folder = f"{PLUGIN_ID}-{version}/"
    with zipfile.ZipFile(zip_path, "w") as zf:
        for name in sorted(files):
            add(zf, folder + name, files[name].read_bytes())


def extract(z: Path, d: Path) -> Path:
    with zipfile.ZipFile(z) as zf:
        for m in zf.infolist():  # no path may leave the folder
            if os.path.isabs(m.filename) or ".." in Path(m.filename).parts:
                raise SystemExit(f"{z.name}: unsafe member {m.filename}")
        zf.extractall(d)
    return d


def load_check(core_root: Path, plugin_dirs: list[Path], checked: Path, repo_root: Path, work: Path) -> None:
    """Installs the plug-in folders into a copy of the released core and runs PluginLoadCheck on ``checked`` (a folder in plugins/)."""
    home = work / "home"
    shutil.copytree(core_root, home)
    for d in plugin_dirs:
        shutil.copytree(d, home / "plugins" / d.name)
    core_jar = next((home / n for n in ("unbbayes.jar",) if (home / n).is_file()), None) or next(
        iter(sorted(home.glob("unbbayes-*.jar"))), None
    )
    if core_jar is None:
        raise SystemExit(f"no core jar in the released core ({core_root.name})")
    cp = os.pathsep.join([str(core_jar), str(home / "lib" / "*")])
    check_classes = work / "check-classes"
    check_classes.mkdir()
    src = repo_root / "src" / "test" / "java" / "unbbayes" / "tools" / "PluginLoadCheck.java"
    subprocess.run(
        ["javac", "--release", "8", "-encoding", "UTF-8", "-nowarn", "-d", str(check_classes), "-cp", cp, str(src)],
        check=True,
    )
    r = subprocess.run(
        [
            "java",
            "-Djava.awt.headless=true",
            f"-Dunbbayes.home={home}",
            "-Dlog4j.configuration=file:/dev/null",
            "-cp",
            os.pathsep.join([cp, str(check_classes)]),
            "unbbayes.tools.PluginLoadCheck",
            str(home / "plugins" / checked.name),
        ],
        capture_output=True,
        text=True,
        check=False,  # its verdict lines are printed first, then a failure stops the build
    )
    verdict = [ln for ln in r.stdout.splitlines() if ln.startswith(("OK ", "FAIL", "FAILED "))]
    print("\n".join("plugin-check: " + ln for ln in verdict))
    if r.returncode != 0:
        sys.stderr.write(r.stderr[-2000:])
        raise SystemExit(f"plugin-check failed (exit {r.returncode})")


def build(args: argparse.Namespace) -> Path:
    repo_root = HERE.parents[2]
    module = repo_root / "modules" / PLUGIN_ID
    plugin_dir = module / "plugins" / PLUGIN_ID
    plugin_xml = plugin_dir / "plugin.xml"
    version, library = plugin_descriptor(plugin_xml.read_text(encoding="utf-8"))
    if args.version is not None and version != args.version:
        raise SystemExit(f"plugin.xml says version {version}, not {args.version}: build from the tag of the release")
    module_version = pom_version((module / "pom.xml").read_text(encoding="utf-8"))
    if args.version is not None and module_version != args.version:
        raise SystemExit(
            f"the module's pom.xml says version {module_version}, not {args.version}: run tools/release/set_versions.py"
        )
    if args.version is not None and build_bridge.is_snapshot(args.core_release):
        raise SystemExit(f"a release builds on a released core, not on {args.core_release}")
    if args.version is not None and args.mebn_from_commit:
        raise SystemExit("a release takes a released MEBN, not --mebn-from-commit")
    out = Path(args.out).resolve()
    out.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="mebn-plugin-zip-") as tmp:
        work = Path(tmp)
        core_zip, mebn_zip, used = build_bridge.core_and_mebn(args, MEBN_MINIMUM_VERSION, work)
        core_dir = extract(core_zip, work / "core")
        mebn_dir = extract(mebn_zip, work / "mebn")
        core_root = next(p for p in core_dir.iterdir() if p.is_dir())
        mebn_root = next(p for p in mebn_dir.iterdir() if p.is_dir() and p.name.startswith("unbbayes.prs.mebn-"))
        dep_jars = build_bridge.jars_of(mebn_root) + build_bridge.jars_of(core_root)
        classes = work / "classes"
        classes.mkdir()
        java_files = sorted(str(p) for p in (module / "src" / "main" / "java").rglob("*.java"))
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
                os.pathsep.join(map(str, dep_jars)),
                *java_files,
            ],
            check=True,
        )
        resources = module / "src" / "main" / "resources"
        if resources.is_dir():
            shutil.copytree(resources, classes, dirs_exist_ok=True)
        if args.program is not None:
            gui = classes / PLUGIN_ID.replace(".", "/") / "gui"
            (gui / "program.properties").write_text(
                program_properties(Path(args.program), Path(args.bridge), args.version), encoding="ascii", newline="\n"
            )
        jar = work / library
        write_module_jar(jar, classes, version)
        zip_path = out / f"{PLUGIN_ID}-{version}-dist.zip"
        write_plugin_zip(
            zip_path,
            version,
            {
                "plugin.xml": plugin_xml,
                "README.txt": plugin_dir / "README.txt",
                "RELEASE.txt": module / "RELEASE.txt",
                library: jar,
            },
        )
        if args.version is not None:
            check_release_zip(zip_path, module_version)
        installed = extract(zip_path, work / "zip") / f"{PLUGIN_ID}-{version}"
        load_check(core_root, [mebn_root, installed], installed, repo_root, work)
    digest = build_bridge.sha256(zip_path)
    (out / (zip_path.name + ".sha256")).write_text(f"{digest}  {zip_path.name}\n")
    print(f"{zip_path} {digest} ({zip_path.stat().st_size} bytes; {used})")
    return zip_path


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument(
        "--version",
        help="the release version, which plugin.xml must give (the release workflow passes it on a tag); default plugin.xml's",
    )
    ap.add_argument("--core-release", default="4.53.0", help="the released core that the plug-in is compiled against")
    ap.add_argument(
        "--program",
        help="the mebn-learning wheel that the release has too; its address and SHA-256 go into the plug-in",
    )
    ap.add_argument("--bridge", help="the release's bridge jar, the same way; needed with --program")
    ap.add_argument("--out", default=str(HERE / "out"))
    ap.add_argument(
        "--core-zip", help="a local copy of the core release asset (still checked against --sums or the release)"
    )
    ap.add_argument("--mebn-zip", help="a local copy of the MEBN plug-in dist asset")
    ap.add_argument("--mebn-from-commit", help="for a check: the MEBN dist ZIP just built from this commit")
    ap.add_argument(
        "--which-mebn",
        action="store_true",
        help="build nothing; print whether a check takes the released MEBN or the one of this commit",
    )
    ap.add_argument("--sums", help="a local SHA256SUMS.txt of the core release (else downloaded)")
    ap.add_argument("--mebn-sums", help="a local SHA256SUMS.txt of the MEBN release (else downloaded)")
    args = ap.parse_args()
    if (args.program is None) != (args.bridge is None):
        ap.error("--program and --bridge go together")
    if args.which_mebn:
        versions = sorted({build_bridge.MEBN_PLUGIN_VERSION, MEBN_MINIMUM_VERSION})
        with tempfile.TemporaryDirectory(prefix="which-mebn-") as tmp:
            answer, why = build_bridge.which_mebn(args, versions, Path(tmp))
        print(why, file=sys.stderr)
        print(answer)
        return 0
    build(args)
    return 0


if __name__ == "__main__":
    sys.exit(main())
