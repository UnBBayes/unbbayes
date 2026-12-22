"""MkDocs hook: build the gallery's downloads and write its entries into the gallery pages (issue #1799).

On every build, ``tools/gallery/downloads.py`` writes each downloadable model's credited ``.net`` file and
the "download all" archive into a temporary folder; this hook adds them to the site under
``gallery/downloads/`` and replaces the marker ``<!-- gallery:downloads -->`` in a page with the
download-all strip and one entry per catalogue model, in the page's language (``pt/`` pages get the
Portuguese copy). The files, their sizes and the entries all come from the catalogue: nothing is typed
by hand, and a downloadable model whose file is missing stops the build.

Configured in mkdocs.yml (``hooks:``).
"""

import pathlib
import posixpath
import sys
import tempfile

from mkdocs.plugins import get_plugin_logger
from mkdocs.structure.files import File

log = get_plugin_logger(__name__)

ROOT = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools" / "gallery"))

import downloads  # noqa: E402

MARKER = "<!-- gallery:downloads -->"
#: Where the files are served, relative to the site root.
FOLDER = "gallery/downloads"

_state = {}


def on_files(files, config):
    tmp = tempfile.TemporaryDirectory(prefix="gallery-downloads-")
    _state["tmp"] = tmp  # kept until the build ends; the files are copied from it
    manifest = downloads.build(ROOT, tmp.name)
    _state["manifest"] = manifest
    names = [item["file"] for item in manifest["models"].values()] + [manifest["zip"]["file"]]
    for name in names:
        files.append(File.generated(config, "%s/%s" % (FOLDER, name), abs_src_path=str(pathlib.Path(tmp.name) / name)))
    log.info("gallery: %d downloads and %s", len(manifest["models"]), manifest["zip"]["file"])
    return files


def prefix_for(page_url):
    """The downloads folder's URL relative to a page's URL (``gallery/`` -> ``downloads/``)."""
    base = posixpath.dirname(page_url.rstrip("/") + "/x") if page_url else ""
    rel = posixpath.relpath(FOLDER, base or ".")
    return rel.rstrip("/") + "/"


def on_page_markdown(markdown, page, config, files):
    if MARKER not in markdown:
        return markdown
    lang = "pt" if page.file.src_uri.startswith("pt/") else "en"
    return markdown.replace(MARKER, downloads.render(_state["manifest"], prefix_for(page.url), lang))


def on_post_build(config):
    tmp = _state.pop("tmp", None)
    if tmp is not None:
        tmp.cleanup()
