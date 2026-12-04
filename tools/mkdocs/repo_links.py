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
"""

import os
import posixpath
import re
from urllib.parse import quote, unquote

from mkdocs.plugins import get_plugin_logger

log = get_plugin_logger(__name__)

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
        if not os.path.exists(local):
            log.warning("Doc file '%s' links to '%s', which does not exist in the repository.",
                        page.file.src_uri, raw)
            return match.group(0)
        kind = 'tree' if os.path.isdir(local) else 'blob'
        url = '%s/%s/%s/%s' % (repo_url, kind, branch, quote(rel.replace(os.sep, '/')))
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
