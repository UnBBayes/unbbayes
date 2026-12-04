"""MkDocs hook: number repeated heading anchors the way GitHub does.

When a page has several headings with the same text, GitHub names their anchors
``#java-example``, ``#java-example-1``, ``#java-example-2``. Python-Markdown's
``toc`` extension uses ``_1``, ``_2`` instead, so links written for github.com
(the pages copied from the wiki have many) would point nowhere in the site.
The slug itself is made GitHub-style by ``pymdownx.slugs.slugify`` in
mkdocs.yml; this hook only changes the suffix of repeated anchors.

Issue #149.
"""

import markdown.extensions.toc as _toc


def _github_unique(id, ids, *args, **kwargs):
    if id and id not in ids:
        ids.add(id)
        return id
    n = 1
    while '%s-%d' % (id, n) in ids:
        n += 1
    new_id = '%s-%d' % (id, n)
    ids.add(new_id)
    return new_id


# Replaced when MkDocs loads this hook, before any page is rendered.
_toc.unique = _github_unique
