# Copyright (C) 2026 UnBBayes contributors. Licensed under the GNU LGPL v3 (see LICENSE.txt).
"""The gallery's downloads: credited ``.net`` files, CREDITS.txt, the "download all" archive, and the
entries of the gallery page (issue #1799; spec: the product designer's comment of 2026-12-16 on #1799).

Everything comes from ``catalogue.py``: a model gets a download button only when ``catalogue.download()``
says ``yes`` (#1798), and every model gets a "Source" link (#1803). Nothing here is typed by hand.

``build(root, out_dir)`` writes, for each ``yes`` model:

- ``<id>.net``: the repository's copy, with the credit written into its ``net { }`` header as four
  ``UnBBayes_gallery*`` properties (the gallery entry, the model's authors, where the file comes from,
  the source and the date checked);
- ``unbbayes-gallery-<date>.zip``: one folder per model, ``<id>/<id>.net`` and ``<id>/CREDITS.txt``,
  ready to unzip into the UnBBayes examples folder.

It returns a manifest (file names, sizes, the archive's size and count) from which ``render()`` writes
the page entries, so the sizes on the page are the built files' sizes.

**Why properties and not ``%`` comments.** The spec asks for a comment block at the top of the file, "in
the comment syntax the NET reader already skips". The core's reader skips none at the top: the first word
must be ``net`` (``NetIO.loadDeclarations``). Inside the ``net { }`` header it ignores every declaration it
does not know, and a quoted value is a single token, so ``UnBBayes_gallery = "...";`` is skipped whole.
A ``%`` line there would be read word by word, and a credit that contains a word such as ``name`` or
``tree`` would be taken as that declaration. The properties are standard Hugin NET syntax too.

The build is standard-library Python 3.8+, needs no Java, and is run by the MkDocs hook
``tools/mkdocs/gallery_downloads.py`` on every docs build. A ``yes`` whose file is missing stops the build
(``MissingFile``), so the site never shows a broken download. Run it alone with::

    python3 -I tools/gallery/downloads.py --out /tmp/gallery-downloads
"""

import argparse
import datetime
import html
import json
import os
import pathlib
import re
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import catalogue  # noqa: E402
import catalogue_bnma as bnma  # noqa: E402  (the models from the BNMA repository, #4141)

#: The gallery page on the docs site; a file's header points back to its entry (``#<id>``).
GALLERY_URL = "https://unbbayes.org/unbbayes/gallery/"

#: Where readers find what the conversion of each BNMA model changed.
BNMA_CHANGES = "https://github.com/UnBBayes/unbbayes/blob/main/examples/gallery/bnma/README.md"

#: A fixed time for every archive member, so two builds of the same files give the same bytes.
ZIP_TIME = (2026, 1, 1, 0, 0, 0)

#: The page copy, EN and PT, from the spec's table (section 5). One change: the spec's linked-only sentence
#: ("its licence doesn't let us share a copy") would be false for the catalogue's linked models, whose
#: files M. Scutari's permission covers (#1894) but which are not bundled yet, so the sentence says that.
COPY = {
    "en": {
        "download": "Download .net",
        "source": "Source",
        "linked_only": "We link to this model: its file isn't in the gallery yet.",
        "cite": "Cite this model",
        "model_by": "Model by {authors}",
        "all": "Download all · {n} models · .zip",
        "all_lead": "Get every model you can download:",
        "all_hint": "Unzip it into your UnBBayes examples folder. Each model has a CREDITS.txt next to it.",
        "more": "{n} more models are linked to their sources; see each entry.",
        "one_more": "1 more model is linked to its source; see its entry.",
        "size": "{nodes} nodes · {arcs} arcs",
        "file_own": "File: UnBBayes's own, LGPL",
        "file_bnlearn": "File: bnlearn's copy (M. Scutari), shared with his permission",
        "classic": "Classic networks",
        "bnma": "Models from the BNMA repository",
        "bnma_lead": "The Bayesian Network Modelling Association (BNMA) keeps a [repository]({url}) of models that their "
        "authors share. The files to download are converted copies, with the same answers as the original files. Their "
        "licence is CC BY, version 3.0 according to the upload form of the site, read on 2026-12-28. The authors give no "
        "warranty, have not checked the copies and do not endorse UnBBayes.",
        "one_decision": "1 decision",
        "decisions": "{n} decisions",
        "title": "Original title: {title}",
        "file_bnma": "File: converted by UnBBayes, [CC BY 3.0]({licence}). [What we changed]({changes})",
    },
    "pt": {
        "download": "Baixar .net",
        "source": "Fonte",
        "linked_only": "Indicamos o link deste modelo: o arquivo dele ainda não está na galeria.",
        "cite": "Como citar este modelo",
        "model_by": "Modelo de {authors}",
        "all": "Baixar todos · {n} modelos · .zip",
        "all_lead": "Baixe todos os modelos que podem ser baixados:",
        "all_hint": "Descompacte na pasta de exemplos do UnBBayes. Cada modelo vem com um CREDITS.txt.",
        "more": "Mais {n} modelos têm link para as suas fontes; veja cada entrada.",
        "one_more": "Mais 1 modelo tem link para a sua fonte; veja a entrada dele.",
        "size": "{nodes} nós · {arcs} arcos",
        "file_own": "Arquivo: do próprio UnBBayes, LGPL",
        "file_bnlearn": "Arquivo: cópia do bnlearn (M. Scutari), distribuída com a permissão dele",
        "classic": "Redes clássicas",
        "bnma": "Modelos do repositório da BNMA",
        "bnma_lead": "A Bayesian Network Modelling Association (BNMA) mantém um [repositório]({url}) de modelos que os "
        "autores compartilham. Os arquivos para baixar são cópias convertidas, com as mesmas respostas dos arquivos "
        "originais. A licença é CC BY, versão 3.0 segundo o formulário de envio do site, lido em 28/12/2026. Os autores não "
        "dão garantia, não conferiram as cópias e não endossam o UnBBayes.",
        "one_decision": "1 decisão",
        "decisions": "{n} decisões",
        "title": "Título original: {title}",
        "file_bnma": "Arquivo: convertido pelo UnBBayes, [CC BY 3.0]({licence}). [O que mudamos]({changes})",
    },
}


class MissingFile(Exception):
    """A ``yes`` model's file is not in the repository: the build stops rather than show a broken button."""


def downloadable(models=None):
    """The ids of the models the gallery may offer, in catalogue order."""
    return [m for m in (models or catalogue.MODELS) if catalogue.download(m)["download"] == "yes"]


def model_by_text(model_id, lang="en"):
    """``Model by <authors> (<year>)``, without the year when the model has none."""
    authors, year = catalogue.model_by(model_id)
    if lang == "pt":
        authors = authors.replace(" and ", " e ")
    text = COPY[lang]["model_by"].format(authors=authors)
    return "%s (%s)" % (text, year) if year else text


def file_origin(model_id, lang="en"):
    """The short "File: ..." line: UnBBayes's own copy, or bnlearn's copy shared with permission."""
    return COPY[lang]["file_own" if model_id in catalogue.OWN_COPIES else "file_bnlearn"]


def credit_properties(model_id):
    """The four ``net { }`` header lines that credit the model, as (key, value) pairs.

    Values are plain ASCII with no double quote, so each stays one quoted token for any NET reader.
    """
    m = catalogue.MODELS[model_id]
    record = catalogue.download(model_id)
    authors, year = catalogue.model_by(model_id)
    by = "Model by %s%s." % (authors, " (%s)" % year if year else "")
    if m["doi"]:
        by += " doi:" + m["doi"]
    props = [
        ("UnBBayes_gallery", "%s, from the UnBBayes gallery: %s#%s" % (m["title"], GALLERY_URL, model_id)),
        ("UnBBayes_gallery_model_by", by),
        ("UnBBayes_gallery_file", record["evidence"]),
        ("UnBBayes_gallery_source", "%s (checked %s)" % (catalogue.source_page(model_id), record["checked"])),
    ]
    for key, value in props:
        if '"' in value or not value.isascii():
            raise ValueError("%s of %s must be ASCII with no double quote: %r" % (key, model_id, value))
    return props


def credited_net(model_id, root):
    """The bytes of the model's ``.net`` file with the credit properties first in its ``net { }`` header.

    Raises ``MissingFile`` when the file is not in the repository, and ``ValueError`` when the file does
    not start with a ``net { }`` header.
    """
    record = catalogue.download(model_id)
    if record["download"] != "yes":
        raise ValueError("%s is not offered for download (%s)" % (model_id, record["evidence"]))
    path = pathlib.Path(root) / record["file"]
    if not path.is_file():
        raise MissingFile("%s: %s is not in the repository" % (model_id, record["file"]))
    data = path.read_bytes()
    head = data.lstrip()
    brace = head.find(b"{")
    if not head.startswith(b"net") or brace < 0 or head[3:brace].strip():
        raise ValueError("%s does not start with a net { } header" % record["file"])
    newline = b"\r\n" if b"\r\n" in data[:200] else b"\n"
    lines = b"".join(
        b'     %s = "%s";%s' % (k.encode("ascii"), v.encode("ascii"), newline)
        for k, v in credit_properties(model_id)
    )
    cut = len(data) - len(head) + brace + 1
    return data[:cut] + newline + lines + data[cut:].lstrip(b"\r\n")


def bnma_net(entry, root):
    """The bytes of a BNMA model's file. Its notice is in its header since the import, so nothing is added."""
    path = pathlib.Path(root) / "examples" / "gallery" / "bnma" / entry["file"]
    if not path.is_file():
        raise MissingFile("%s: %s is not in the repository" % (entry["id"], path.name))
    return path.read_bytes()


def bnma_credits(entry):
    """CREDITS.txt of a BNMA model: its whole notice, as CC BY 3.0 asks for with every copy."""
    n = entry["notice"]
    lines = [entry["title"], "=" * len(entry["title"]), "", "Model by %s." % n["authors"], ""]
    if entry["citation"]:
        lines.append("Cite: " + entry["citation"] + (" doi:" + entry["doi"] if entry["doi"] else ""))
    lines += ["Source: " + n["page"], "Licence: " + n["licence"], "Copyright: " + n["copyright"],
              "What we changed: " + n["changes"], n["warranty"] + " " + n["endorsement"],
              "Original file: SHA-256 %s, downloaded %s" % (entry["source"]["sha256"], entry["source"]["retrieved"]),
              "Gallery entry: %s#%s" % (GALLERY_URL, bnma_anchor(entry["id"]))]
    if entry["id"] in bnma.NOTES:
        lines.append("Note: " + bnma.NOTES[entry["id"]][0])
    return "\n".join(lines) + "\n"


def bnma_anchor(model_id):
    """The model's anchor on the gallery page. It can't meet an id of the classic networks."""
    return "bnma-" + model_id


def by_name(ids):
    """BNMA model ids in the order of the names that the page shows."""
    return sorted(ids, key=lambda i: bnma.SHOWN[i][0].lower())


def credits_txt(model_id):
    """CREDITS.txt for the model's folder in the archive: citation, source, licence evidence, date checked."""
    m = catalogue.MODELS[model_id]
    record = catalogue.download(model_id)
    lines = [
        m["title"],
        "=" * len(m["title"]),
        "",
        model_by_text(model_id) + ".",
        "",
        "Cite: " + m["citation"] + (" doi:" + m["doi"] if m["doi"] else ""),
        "Source: " + catalogue.source_page(model_id),
        "File: " + record["evidence"] + ".",
        "Checked: " + record["checked"],
        "Gallery entry: %s#%s" % (GALLERY_URL, model_id),
    ]
    if m.get("parameters_from"):
        lines.append("Parameters: " + m["parameters_from"] + ".")
    if m.get("note"):
        lines.append("Note: " + m["note"] + ".")
    differs = catalogue.OWN_COPIES.get(model_id, {}).get("differs")
    if differs:
        lines.append("Note: " + differs["en"])
    return "\n".join(lines) + "\n"


def human_size(n):
    """``2 KB``, ``140 KB``, ``1.2 MB``; ``None`` (no label) when the size is unknown or zero."""
    if not n:
        return None
    if n < 1024:
        return "%d B" % n
    if n < 1024 * 1024:
        return "%d KB" % max(1, round(n / 1024))
    return "%.1f MB" % (n / (1024 * 1024))


def build(root, out_dir, date=None, models=None):
    """Write every ``yes`` model's credited ``.net`` file and the archive into ``out_dir``; return the manifest.

    ``date`` (``YYYY-MM-DD``, default today in UTC) names the archive. The manifest is
    ``{"models": {id: {"file", "size"}}, "zip": {"file", "size", "count"}, "linked": [ids], "bnma": {id: entry}}``:
    ``models`` has every file, and ``bnma`` the gallery.yaml entries of those from the BNMA repository (#4141).
    """
    date = date or datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
    out = pathlib.Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)
    ids = downloadable(models)
    manifest = {"models": {}, "linked": [m for m in (models or catalogue.MODELS) if m not in ids], "bnma": {}}
    members = [(m, credited_net(m, root), credits_txt(m)) for m in ids]
    if models is None:
        entries = bnma.entries(root)
        for m in by_name(bnma.MODELS):
            members.append((m, bnma_net(entries[m], root), bnma_credits(entries[m])))
            manifest["bnma"][m] = entries[m]
    archive = out / ("unbbayes-gallery-%s.zip" % date)
    with zipfile.ZipFile(archive, "w", zipfile.ZIP_DEFLATED) as z:
        for model_id, data, credits in members:
            if model_id in manifest["models"]:
                raise ValueError("two models have the id %s" % model_id)
            (out / (model_id + ".net")).write_bytes(data)
            manifest["models"][model_id] = {"file": model_id + ".net", "size": len(data)}
            for name, content in (("%s.net" % model_id, data), ("CREDITS.txt", credits.encode("utf-8"))):
                info = zipfile.ZipInfo("%s/%s" % (model_id, name), ZIP_TIME)
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o644 << 16
                z.writestr(info, content)
    manifest["zip"] = {"file": archive.name, "size": archive.stat().st_size, "count": len(members)}
    return manifest


def _button_label(text, size):
    return "%s · %s" % (text, size) if size else text


def render_download_all(manifest, prefix, lang="en"):
    """The "download all" strip at the top of the gallery page (spec section 2)."""
    c = COPY[lang]
    z = manifest["zip"]
    label = _button_label(c["all"].format(n=z["count"]), human_size(z["size"]))
    linked = len(manifest["linked"]) + (len(bnma.LINKED) if manifest["bnma"] else 0)
    more = "" if not linked else " " + (c["one_more"] if linked == 1 else c["more"].format(n=linked))
    return (
        '<p class="gallery-all">%s <a class="md-button md-button--primary" href="%s%s" download="%s">'
        '<span aria-hidden="true">⬇</span> %s</a></p>\n\n<p class="gallery-hint">%s%s</p>\n'
        % (html.escape(c["all_lead"]), prefix, z["file"], z["file"], html.escape(label),
           html.escape(c["all_hint"]), html.escape(more))
    )


def render_entry(model_id, manifest, prefix, lang="en"):
    """One model's entry (spec section 1): title, size, the buttons, the credit line, "Cite this model"."""
    c = COPY[lang]
    m = catalogue.MODELS[model_id]
    source = '<a href="%s">%s ↗</a>' % (html.escape(catalogue.source_page(model_id)), c["source"])
    item = manifest["models"].get(model_id)
    if item:
        label = _button_label(c["download"], human_size(item["size"]))
        actions = (
            '<a class="md-button md-button--primary gallery-download" href="%s%s" download="%s">'
            '<span aria-hidden="true">⬇</span> %s</a> %s'
            % (prefix, item["file"], item["file"], html.escape(label), source)
        )
    else:
        actions = (
            '<a class="md-button md-button--primary gallery-source" href="%s">%s ↗</a> %s'
            % (html.escape(catalogue.source_page(model_id)), c["source"], html.escape(c["linked_only"]))
        )
    credit = html.escape(model_by_text(model_id, lang))
    if m["doi"]:
        credit += ' · <a href="https://doi.org/%s">doi:%s</a>' % (html.escape(m["doi"]), html.escape(m["doi"]))
    if item:
        credit += "<br>" + html.escape(file_origin(model_id, lang))
    differs = catalogue.OWN_COPIES.get(model_id, {}).get("differs")
    note = '<p class="gallery-note">%s</p>\n\n' % html.escape(differs[lang]) if differs and item else ""
    cite = m["citation"] + (" doi:" + m["doi"] if m["doi"] else "")
    return (
        '<div class="gallery-entry" id="%s" markdown>\n\n'
        "### %s\n\n"
        '<p class="gallery-size">%s</p>\n\n'
        '<p class="gallery-actions">%s</p>\n\n'
        '<p class="gallery-credit">%s</p>\n\n'
        "%s"
        '??? quote "%s"\n\n'
        "    ```text\n    %s\n    ```\n\n"
        "</div>\n"
        % (model_id, m["title"], html.escape(c["size"].format(nodes=m["nodes"], arcs=m["arcs"])), actions,
           credit, note, c["cite"], cite)
    )


def _markdown_links(text):
    """Escaped HTML for ``text``, with its [label](address) links."""
    return re.sub(r"\[([^]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', html.escape(text))


def render_bnma_entry(model_id, manifest, prefix, lang="en"):
    """One model from the BNMA repository, with a download or as a link (the Product designer's rules on #4141)."""
    c, i = COPY[lang], ("en", "pt").index(lang)
    entry = manifest["bnma"].get(model_id)
    m = bnma.MODELS.get(model_id) or bnma.LINKED[model_id]
    name, about = bnma.SHOWN[model_id][0], bnma.SHOWN[model_id][1 + i]
    source = html.escape(bnma.page(model_id))
    parts = ["### %s" % name, "<p>%s</p>" % html.escape(about)]
    if entry:
        size = c["size"].format(nodes=entry["nodes"], arcs=entry["arcs"])
        if entry["decisions"]:
            size += " · " + (c["one_decision"] if entry["decisions"] == 1 else c["decisions"].format(n=entry["decisions"]))
        item = manifest["models"][model_id]
        parts += ['<p class="gallery-size">%s</p>' % html.escape(size),
                  '<p class="gallery-actions"><a class="md-button md-button--primary gallery-download" href="%s%s" '
                  'download="%s"><span aria-hidden="true">⬇</span> %s</a> <a href="%s">%s ↗</a></p>'
                  % (prefix, item["file"], item["file"], html.escape(_button_label(c["download"], human_size(item["size"]))),
                     source, c["source"])]
    else:
        parts.append('<p class="gallery-actions"><a class="md-button md-button--primary gallery-source" href="%s">%s ↗</a> '
                     '%s</p>' % (source, c["source"], html.escape(c["linked_only"])))
    authors = m["authors"].replace(" and ", " e ") if lang == "pt" else m["authors"]
    credit = html.escape(c["model_by"].format(authors=authors))
    if name != m["title"]:
        credit += " · " + html.escape(c["title"].format(title=m["title"]))
    if entry:
        credit += "<br>" + _markdown_links(c["file_bnma"].format(licence=bnma.LICENCE["url"], changes=BNMA_CHANGES))
    parts.append('<p class="gallery-credit">%s</p>' % credit)
    if model_id in bnma.NOTES:
        parts.append('<p class="gallery-note">%s</p>' % html.escape(bnma.NOTES[model_id][i]))
    if entry:
        cite = entry["citation"] or "%s. %s. BNMA, %s" % (m["authors"], m["title"], bnma.page(model_id))
        parts.append('??? quote "%s"\n\n    ```text\n    %s\n    ```'
                     % (c["cite"], cite + (" doi:" + entry["doi"] if entry["doi"] else "")))
    return '<div class="gallery-entry" id="%s" markdown>\n\n%s\n\n</div>\n' % (bnma_anchor(model_id), "\n\n".join(parts))


def render(manifest, prefix, lang="en"):
    """The gallery page's generated part: the download-all strip, then every catalogue model's entry.

    ``prefix`` is the URL of the downloads folder relative to the page (``downloads/`` from the gallery
    page). The classic networks come first, in catalogue order, then the models from the BNMA repository, by name. In
    both groups the downloadable models come before the linked-only ones.
    """
    c = COPY[lang]
    order = [m for m in manifest["models"] if m not in manifest["bnma"]] + list(manifest["linked"])
    parts = [render_download_all(manifest, prefix, lang)]
    if manifest["bnma"]:
        parts.append("## %s\n" % c["classic"])
    parts += [render_entry(m, manifest, prefix, lang) for m in order]
    if manifest["bnma"]:
        parts.append("## %s\n\n%s\n" % (c["bnma"], c["bnma_lead"].format(url=bnma.REPOSITORY_URL)))
        parts += [render_bnma_entry(m, manifest, prefix, lang) for m in list(manifest["bnma"]) + by_name(bnma.LINKED)]
    return "\n".join(parts)


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    parser.add_argument("--out", required=True, help="folder for the .net files and the archive")
    parser.add_argument("--date", help="the archive's date, YYYY-MM-DD (default: today, UTC)")
    args = parser.parse_args(argv)
    root = pathlib.Path(__file__).resolve().parents[2]
    print(json.dumps(build(root, args.out, args.date), indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
