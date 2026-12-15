"""The Python tutorial's code, run as written against a real server (#1965).

``docs/tutorials/python.md`` shows code and, after it, the output it prints. These tests take the
code blocks from the page itself, run them, and compare what they print with the page's output
blocks, so the tutorial can't drift from the package. The runs need a server
(``UNBBAYES_LIVE_URL``: python.yml's live job sets it); every test needs the page (a checkout, not
an sdist).

The page passes ``jar="unbbayes-web-1.1.0.jar"`` to ``server.start()``; here ``UNBBAYES_URL`` names
the live server instead, so ``start()`` uses it and the jar argument is dropped.
"""

from __future__ import annotations

import contextlib
import io
import os
import re
from pathlib import Path

import pytest

import unbbayes

URL = os.environ.get("UNBBAYES_LIVE_URL")
ROOT = Path(__file__).resolve().parents[2]
PAGES = [ROOT / "docs" / "tutorials" / "python.md", ROOT / "docs" / "pt" / "tutorial-python.md"]
EXAMPLES = ROOT / "examples" / "bn" / "net"

pytestmark = pytest.mark.skipif(not PAGES[0].is_file(), reason="the docs are not here (an sdist)")
live = pytest.mark.skipif(not URL, reason="UNBBAYES_LIVE_URL is not set")

#: A ```python block, and the ```text block right after it when there is one.
BLOCK = re.compile(r"```python\n(.*?)```\s*(?:```text\n(.*?)```)?", re.S)


def blocks(page: Path) -> list[tuple[str, str | None]]:
    """The page's Python blocks, each with the output block that follows it (or ``None``)."""
    return [(code, out) for code, out in BLOCK.findall(page.read_text(encoding="utf-8"))]


def run(code: str, namespace: dict | None = None) -> str:
    """Runs one block in ``namespace``, from the examples folder, and returns what it printed."""
    code = code.replace(
        'unbbayes.server.start(jar="unbbayes-web-1.1.0.jar")', "unbbayes.server.start()"
    )
    printed = io.StringIO()
    with contextlib.chdir(EXAMPLES), contextlib.redirect_stdout(printed):
        exec(compile(code, "tutorial", "exec"), namespace if namespace is not None else {})
    return printed.getvalue()


@pytest.fixture
def live_server(monkeypatch: pytest.MonkeyPatch) -> None:
    """``server.start()`` and ``unbbayes.open`` use the live server."""
    monkeypatch.setenv("UNBBAYES_URL", URL or "")
    monkeypatch.delenv("UNBBAYES_JAR", raising=False)


def rain_network() -> unbbayes.Network:
    """The network that step 4 builds, for the steps that go on with it."""
    rain = unbbayes.new("Rain")
    rain.add_node("Rain", ["yes", "no"]).add_node("Wet", ["yes", "no"]).add_edge("Rain", "Wet")
    rain.set_cpt("Rain", [0.2, 0.8]).set_cpt("Wet", [[0.9, 0.1], [0.1, 0.9]])
    return rain


@pytest.mark.parametrize("page", PAGES, ids=["en", "pt"])
def test_the_two_pages_show_the_same_code_and_outputs(page: Path) -> None:
    # PT translates the prose and the comments; the code's statements and the outputs stay the same
    def strip_comments(code: str) -> str:
        return "\n".join(line.split("#")[0].rstrip() for line in code.splitlines())

    en, pt = blocks(PAGES[0]), blocks(page)
    assert [(strip_comments(c), o) for c, o in pt] == [(strip_comments(c), o) for c, o in en]


@live
@pytest.mark.usefixtures("live_server")
def test_steps_3_and_4_print_what_the_page_shows() -> None:
    steps = [(code, out) for code, out in blocks(PAGES[0]) if "server.start(" in code]
    assert len(steps) == 2, "step 3 (Asia) and step 4 (Rain)"
    session: dict = {}  # one namespace, as in a reader's session: step 4 uses step 3's import
    for code, expected in steps:
        assert expected is not None
        assert run(code, session).strip() == expected.strip()


@live
@pytest.mark.usefixtures("live_server")
def test_step_5_runs_any_action_and_a_batch() -> None:
    code = next(code for code, _ in blocks(PAGES[0]) if "net.batch(" in code)
    net = rain_network()
    try:
        run(code, {"net": net})
        description = net.describe()
        assert sorted(n["name"] for n in description["nodes"]) == ["Rain", "Sprinkler", "WetGrass"]
        assert {"from": "Sprinkler", "to": "WetGrass"} in description["edges"]
    finally:
        net.delete()


@live
@pytest.mark.usefixtures("live_server")
def test_step_6_prints_the_error_the_page_shows() -> None:
    code, expected = next((c, o) for c, o in blocks(PAGES[0]) if "except UnBBayesError" in c)
    rain = rain_network()
    try:
        assert expected is not None
        assert run(code, {"rain": rain}).strip() == expected.strip()
    finally:
        rain.delete()
