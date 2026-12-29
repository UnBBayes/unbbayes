"""The Java bridge jar of a release: fetch it once, check it, keep it in the user cache (#2100).

``export`` and ``query`` run Java (the MEBN classes of UnBBayes). A release ships that side as one jar, ``mebn-learning-bridge-<version>.jar``
with its ``.sha256``, attached to the GitHub release ``mebn-learning-v<version>`` (built by ``bridge/build_bridge.py`` from the released core and
the released MEBN plug-in). ``mebn-learning setup-java`` downloads the one of this package's own version, checks the checksum and stores it in
the cache; ``export`` and ``query`` use it when ``--classpath`` and ``$MEBN_LEARNING_CLASSPATH`` are not set. No Maven, nothing built.

Besides the jar the run needs a small "home" folder next to it: the released MEBN plug-in reads its PR-OWL definitions from a file on the class
path (not from inside a jar), and the core looks for a ``plugins`` folder under ``-Dunbbayes.home`` (without one it prints a warning on stderr).
:func:`prepare_home` makes both from the jar.
"""

from __future__ import annotations

import contextlib
import hashlib
import os
import shutil
import sys
import tempfile
import urllib.error
import urllib.request
import zipfile
from collections.abc import Iterator
from importlib import metadata
from pathlib import Path

CACHE_ENV = "MEBN_LEARNING_CACHE"
URL_BASE_ENV = "MEBN_LEARNING_BRIDGE_URL_BASE"
DEFAULT_URL_BASE = "https://github.com/UnBBayes/unbbayes/releases/download"
OWL = "pr-owl/pr-owl1-base.owl"


class BridgeError(RuntimeError):
    """The bridge jar could not be fetched or checked; the message says what to do. ``setup-java --sha256`` exits with
    ``exit_code``, so that the plug-in's window knows what went wrong."""

    exit_code = 1


class WrongFileError(BridgeError):
    """What was downloaded is not the published file; nothing was stored."""

    exit_code = 3


class FetchError(BridgeError):
    """The download did not work."""

    exit_code = 4


class SaveError(BridgeError):
    """The jar was downloaded, or was there, and its folder can't be written: a full disk, or no permission (#3252)."""

    exit_code = 5


@contextlib.contextmanager
def _saving(folder: Path) -> Iterator[None]:
    try:
        yield
    except OSError as e:
        raise SaveError(f"the Java part couldn't be saved in {folder}: {e}") from None


def package_version() -> str:
    try:
        return metadata.version("mebn-learning")
    except metadata.PackageNotFoundError:  # pragma: no cover - run from a source tree without an install
        raise BridgeError("the version of mebn-learning is unknown (the package is not installed)") from None


def cache_dir() -> Path:
    """``$MEBN_LEARNING_CACHE``, else the user's cache folder (``~/Library/Caches``, ``$XDG_CACHE_HOME`` or ``~/.cache``, ``%LOCALAPPDATA%``)."""
    env = os.environ.get(CACHE_ENV)
    if env:
        return Path(env)
    if sys.platform == "darwin":
        base = Path.home() / "Library" / "Caches"
    elif sys.platform == "win32":
        base = Path(os.environ.get("LOCALAPPDATA") or Path.home() / "AppData" / "Local")
    else:
        base = Path(os.environ.get("XDG_CACHE_HOME") or Path.home() / ".cache")
    return base / "mebn-learning"


def jar_name(version: str) -> str:
    return f"mebn-learning-bridge-{version}.jar"


def cached_jar(version: str | None = None) -> Path:
    v = version or package_version()
    return cache_dir() / "bridge" / v / jar_name(v)


def release_url(version: str, base: str | None = None) -> str:
    root = (base or os.environ.get(URL_BASE_ENV) or DEFAULT_URL_BASE).rstrip("/")
    return f"{root}/mebn-learning-v{version}/{jar_name(version)}"


def _read(url: str) -> bytes:
    try:
        with urllib.request.urlopen(url, timeout=120) as r:
            return r.read()
    except urllib.error.HTTPError as e:
        raise FetchError(
            f"{url}: HTTP {e.code}. A bridge jar is published with each release; a development checkout has none. "
            "Build it instead (python/mebn-learning/docs/export-mtheory.md, 'Developers')."
        ) from None
    except (urllib.error.URLError, OSError) as e:
        raise FetchError(f"{url}: {getattr(e, 'reason', e)}. Check the network, or pass --classpath.") from None


def sha256_of(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def prepare_home(jar: Path) -> Path:
    """The folder next to ``jar`` that goes on the class path and is ``-Dunbbayes.home``: ``pr-owl/pr-owl1-base.owl`` and an empty ``plugins``."""
    home = jar.with_name(jar.name + ".home")
    owl = home / OWL
    if not owl.is_file():
        try:
            with zipfile.ZipFile(jar) as zf:
                data = zf.read(OWL)
        except (OSError, KeyError, zipfile.BadZipFile):
            raise BridgeError(f"{jar} is not a mebn-learning bridge jar (no {OWL} inside)") from None
        owl.parent.mkdir(parents=True, exist_ok=True)
        # atomic: two exports on a fresh cache must never read a half-written file
        fd, tmp = tempfile.mkstemp(dir=owl.parent, prefix=".part-")
        try:
            with os.fdopen(fd, "wb") as f:
                f.write(data)
            os.replace(tmp, owl)
        finally:
            if os.path.exists(tmp):
                os.unlink(tmp)
    (home / "plugins").mkdir(exist_ok=True)
    return home


def check_cached(jar: Path) -> None:
    """A jar in the cache must still match the checksum stored beside it when it was fetched (a truncated or edited file fails loudly)."""
    sidecar = jar.with_name(jar.name + ".sha256")
    if not sidecar.is_file():
        return  # a jar put there by hand, without a checksum: the user's own
    want = (sidecar.read_text().split() or [""])[0].lower()
    if sha256_of(jar) != want:
        raise BridgeError(
            f"{jar} does not match its stored sha256 (a partial or changed file); run `mebn-learning setup-java --force`"
        )


def setup_java(
    version: str | None = None, url_base: str | None = None, force: bool = False, sha256: str | None = None
) -> Path:
    """Downloads the bridge jar of ``version`` (default: this package's), checks its sha256 and keeps it in the cache. Returns the jar.

    ``sha256`` is the fingerprint the jar must have. Without it, the one published beside the jar is used, which only shows that the
    download is whole. With it, a jar already in the cache is checked too, and one that differs is removed and fetched again (#3017).
    """
    v = version or package_version()
    dest = cached_jar(v)
    if sha256 is not None and dest.is_file() and sha256_of(dest) != sha256.lower():
        with _saving(dest.parent):
            dest.unlink()  # before the download: if that fails, the wrong jar must not be used
    if dest.is_file() and not force:
        if sha256 is None:
            check_cached(dest)
        with _saving(dest.parent):
            if sha256 is not None:
                dest.with_name(dest.name + ".sha256").write_text(f"{sha256.lower()}  {dest.name}\n")
            prepare_home(dest)
        return dest
    url = release_url(v, url_base)
    if sha256 is None:
        want_line = _read(url + ".sha256").decode("utf-8", "replace").split()
        if not want_line:
            raise BridgeError(f"{url}.sha256 is empty")
        want = want_line[0].lower()
    else:
        want = sha256.lower()
    data = _read(url)
    got = hashlib.sha256(data).hexdigest()
    if got != want:
        raise WrongFileError(f"{url}: sha256 is {got}, it should be {want}; nothing was stored")
    with _saving(dest.parent):
        dest.parent.mkdir(parents=True, exist_ok=True)
        fd, tmp = tempfile.mkstemp(dir=dest.parent, prefix=".part-")
        try:
            with os.fdopen(fd, "wb") as f:
                f.write(data)
            os.replace(tmp, dest)
        finally:
            if os.path.exists(tmp):
                os.unlink(tmp)
        (dest.parent / (dest.name + ".sha256")).write_text(f"{got}  {dest.name}\n")
        shutil.rmtree(dest.with_name(dest.name + ".home"), ignore_errors=True)
        prepare_home(dest)
    return dest


def classpath_for(jar: Path) -> tuple[str, list[str]]:
    """The class path (the home folder FIRST, then the jar) and the extra JVM options (``-Dunbbayes.home``) for a bridge jar.

    The home folder goes first because the jar holds the OWL file too and the MEBN plug-in needs the one found on the class path to be a real file.
    """
    check_cached(jar)
    home = prepare_home(jar)
    return os.pathsep.join([str(home), str(jar)]), [f"-Dunbbayes.home={home}"]
