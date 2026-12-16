"""MkDocs hook: turn links to repository files outside docs/ into github.com links.

The Markdown under docs/ links to source files, examples and LICENSE.txt with
relative paths (for example ``../../src/main/java/unbbayes/Main.java``), which
work when the page is read on github.com. MkDocs only knows the files under
docs/, so in the site those links would be broken. This hook rewrites them to
``<repo_url>/blob/<source_branch>/<path>`` (``tree`` for folders) before the
page is rendered.

A link to a repository path that does not exist is reported as a warning, so
``mkdocs build --strict`` fails on it like on any other broken link.

Configured in mkdocs.yml (``hooks:``, ``repo_url``, ``extra.source_branch``).
Issue #149.

In a composed site (#2158, tools/mkdocs/compose_site.py) the tree holds ``compose-sources.json``. A page laid over the
site from a product's tag then links to source files at that tag, not at ``source_branch``, and a link counts as broken
only when the file is missing at that tag. Every page also gets a stamp,
``<meta name="unbbayes-docs-source" content="<product> <tag>">``, which tools/mkdocs/check_live.py reads on the live site.
"""

import json
import os
import posixpath
import re
import subprocess
from urllib.parse import quote, unquote

from mkdocs.plugins import get_plugin_logger

log = get_plugin_logger(__name__)

SOURCES = 'compose-sources.json'
_sources_cache = {}
_exists_cache = {}


def compose_sources(repo_root):
    """The composed site's sources map (compose_site.py), or None when the tree is a plain checkout."""
    if repo_root not in _sources_cache:
        path = os.path.join(repo_root, SOURCES)
        _sources_cache[repo_root] = json.load(open(path)) if os.path.exists(path) else None
    return _sources_cache[repo_root]


def page_source(sources, src_uri):
    """(product, tag) a page of the composed site came from; ('site', site tag) when no product claims it."""
    entry = sources['pages'].get('docs/' + src_uri)
    return (entry['product'], entry['tag']) if entry else ('site', sources['site'])


def object_type(git_dir, tag, rel):
    """'blob' or 'tree' for ``rel`` at ``tag`` in the repository at ``git_dir``, or None when it does not exist."""
    key = (tag, rel)
    if key not in _exists_cache:
        run = subprocess.run(['git', '--git-dir', git_dir, 'cat-file', '-t', '%s:%s' % (tag, rel)],
                             capture_output=True, text=True)
        _exists_cache[key] = run.stdout.strip() if run.returncode == 0 else None
    return _exists_cache[key]

# Inline links and images: [text](target "title") / ![alt](target).
_LINK = re.compile(r'(\]\()(<[^>]+>|[^)\s]+)((?:\s+"[^"]*")?\))')
_FENCE = re.compile(r'^(\s*)(`{3,}|~{3,})')
_SCHEME = re.compile(r'^[a-zA-Z][a-zA-Z0-9+.-]*:')
_CODE_SPAN = re.compile(r'(`+)(?:.|\n)*?(?<!`)\1(?!`)')


def _split_code(markdown):
    """Yield (is_code, text) chunks so links inside fenced code blocks are left alone."""
    chunk, in_code, fence = [], False, None
    for line in markdown.splitlines(keepends=True):
        m = _FENCE.match(line)
        if m and (not in_code or m.group(2)[0] == fence[0] and len(m.group(2)) >= len(fence)):
            if not in_code:
                yield False, ''.join(chunk)
                chunk, in_code, fence = [line], True, m.group(2)
            else:
                chunk.append(line)
                yield True, ''.join(chunk)
                chunk, in_code, fence = [], False, None
            continue
        chunk.append(line)
    yield in_code, ''.join(chunk)


def on_page_markdown(markdown, page, config, files, **kwargs):
    docs_dir = os.path.abspath(config['docs_dir'])
    repo_root = os.path.dirname(os.path.abspath(config['config_file_path']))
    repo_url = (config.get('repo_url') or '').rstrip('/')
    branch = config['extra'].get('source_branch', 'main')
    page_dir = posixpath.dirname(page.file.src_uri)
    # A page laid over the composed site from a product's tag links to the code of that release (#2158).
    sources = compose_sources(repo_root)
    overlay_tag = None
    if sources:
        product, tag = page_source(sources, page.file.src_uri)
        if product != 'site':
            overlay_tag = branch = tag

    def rewrite(match):
        target = match.group(2)
        bracketed = target.startswith('<')
        raw = target[1:-1] if bracketed else target
        if _SCHEME.match(raw) or raw.startswith(('#', '/')):
            return match.group(0)
        path, sep, anchor = raw.partition('#')
        if not path:
            return match.group(0)
        local = os.path.normpath(os.path.join(docs_dir, page_dir, unquote(path)))
        if local == docs_dir or local.startswith(docs_dir + os.sep):
            return match.group(0)  # inside docs/: MkDocs checks it
        rel = os.path.relpath(local, repo_root)
        if rel.startswith('..'):
            return match.group(0)  # outside the repository: MkDocs reports it
        rel_posix = rel.replace(os.sep, '/')
        if overlay_tag:
            present = object_type(sources['git_dir'], overlay_tag, rel_posix) is not None
        else:
            present = os.path.exists(local)
        if not present:
            log.warning("Doc file '%s' links to '%s', which does not exist in the repository.",
                        page.file.src_uri, raw)
            return match.group(0)
        if overlay_tag:
            kind = 'tree' if object_type(sources['git_dir'], overlay_tag, rel_posix) == 'tree' else 'blob'
        else:
            kind = 'tree' if os.path.isdir(local) else 'blob'
        url = '%s/%s/%s/%s' % (repo_url, kind, branch, quote(rel_posix))
        if sep:
            url += '#' + anchor
        return match.group(1) + url + match.group(3)

    def rewrite_text(text):
        # Leave `inline code` alone too.
        out, pos = [], 0
        for m in _CODE_SPAN.finditer(text):
            out.append(_LINK.sub(rewrite, text[pos:m.start()]))
            out.append(m.group(0))
            pos = m.end()
        out.append(_LINK.sub(rewrite, text[pos:]))
        return ''.join(out)

    return ''.join(text if is_code else rewrite_text(text)
                   for is_code, text in _split_code(markdown))


def on_post_page(output, page, config, **kwargs):
    """Stamp each page of a composed site with the release it came from (#2158); a plain build is left as it is."""
    repo_root = os.path.dirname(os.path.abspath(config['config_file_path']))
    sources = compose_sources(repo_root)
    if not sources:
        return output
    product, tag = page_source(sources, page.file.src_uri)
    meta = '<meta name="unbbayes-docs-source" content="%s %s">' % (product, tag)
    return output.replace('</head>', meta + '</head>', 1)
