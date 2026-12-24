"""#2078: 0.2.0 ships with a documented known issue, not a silent answer.

A query on an entity whose subclass is unobserved gets the family's default
(gate-false) distribution, because the learner treats subclass membership as
given. The export docs and the 0.2.0 release notes must state it, suggest
observing the subclass as the workaround, and link the real fix, #2077.
"""

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EXPORT_DOC = (ROOT / "docs" / "export-mtheory.md").read_text()
CHANGELOG = (ROOT / "CHANGELOG.md").read_text()


def _section_020(text: str) -> str:
    """The 0.2.0 section of the changelog (its heading says "unreleased" or the release date), up to the 0.1.0 heading."""
    return re.split(r"^## 0\.2\.0\b.*$", text, maxsplit=1, flags=re.MULTILINE)[1].split("## 0.1.0", 1)[0]


def test_export_doc_states_the_unknown_subclass_known_issue():
    assert "Known issue" in EXPORT_DOC
    assert "subclass is unobserved" in EXPORT_DOC
    assert "default distribution" in EXPORT_DOC
    assert "gate-false" in EXPORT_DOC
    assert "treats subclass membership as given" in EXPORT_DOC
    assert "not marginalised" in EXPORT_DOC or "does not marginalise" in EXPORT_DOC


def test_export_doc_gives_the_workaround_and_links_the_fix():
    assert "observe the subclass" in EXPORT_DOC
    assert "subclass finding for every queried entity" in EXPORT_DOC
    assert "https://github.com/UnBBayes/unbbayes/issues/2077" in EXPORT_DOC


def test_changelog_020_states_the_known_issue():
    section = _section_020(CHANGELOG)
    assert "Known issue" in section
    assert "subclass is unobserved" in section
    assert "default distribution" in section
    assert "gate-false" in section
    assert "treats subclass membership as given" in section
    assert "observe the subclass" in section
    assert "https://github.com/UnBBayes/unbbayes/issues/2077" in section
    assert "docs/export-mtheory.md" in section
