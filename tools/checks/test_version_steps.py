"""Each component's next version is one step from its last released number (#2064).

``tools/release/versions.txt`` gives the next version of every component. versioning.md §4: a plug-in's next
release raises its own minor and resets the patch when it has a feature, or raises only the patch when it has fixes
only, counting from the number it last shipped. Three sampling plug-ins went wrong in the old running-count style
(Monte Carlo 1.1.3 -> 1.2.3, Gibbs 1.3.4 -> 1.4.4, Likelihood Weighting 1.2.1 -> 1.3.1, where §4 gives 1.2.0,
1.4.0 and 1.3.0), and nothing caught it before the release kit.

A line whose comment names its last release, ``# <x.y.z> (released) + ...``, is checked: with "feature" in the
comment the version must be ``x.(y+1).0``, otherwise ``x.y.(z+1)``. Lines without "(released)" (older counts,
plug-ins with no change) are not checked; write "(released)" when a component's next number is set. Only the
standard library, so CI's ``python3 -m unittest discover tools/checks`` runs it.
"""

from __future__ import annotations

import re
import unittest
from pathlib import Path

VERSIONS = Path(__file__).resolve().parents[2] / "tools" / "release" / "versions.txt"
LINE = re.compile(r"^(?P<name>\S+)\s+(?P<next>\d+\.\d+\.\d+)\s+#\s*(?P<base>\d+\.\d+\.\d+) \(released\)(?P<rest>.*)$")


def expected_next(base: str, rest: str) -> str:
    """The §4 successor of ``base``: the minor raised and the patch reset when ``rest`` names a feature,
    otherwise the patch raised."""
    major, minor, patch = (int(x) for x in base.split("."))
    if re.search(r"\bfeatures?\b", rest):
        return f"{major}.{minor + 1}.0"
    return f"{major}.{minor}.{patch + 1}"


def wrong_steps(text: str) -> list[str]:
    """One message per checked line of ``text`` (versions.txt) whose next version isn't one step."""
    bad = []
    for line in text.splitlines():
        m = LINE.match(line.strip())
        if m and m["next"] != expected_next(m["base"], m["rest"]):
            bad.append(f'{m["name"]}: {m["next"]}, but {m["base"]} (released){m["rest"]} gives '
                       f'{expected_next(m["base"], m["rest"])}')
    return bad


class VersionStepsTest(unittest.TestCase):
    def test_lines_are_checked(self):
        # guards the test: the sampling plug-ins of #2064 are among the checked lines
        checked = [l for l in VERSIONS.read_text(encoding="utf-8").splitlines() if LINE.match(l.strip())]
        names = {LINE.match(l.strip())["name"] for l in checked}
        self.assertTrue({"unbbayes.simulation.montecarlo.sampling", "unbbayes.simulation.sampling.GibbsSampling",
                         "unbbayes.simulation.likelihoodweighting.inference"} <= names)

    def test_every_next_version_is_one_step(self):
        self.assertEqual(wrong_steps(VERSIONS.read_text(encoding="utf-8")), [])

    def test_the_old_running_count_is_caught(self):
        text = ("a 1.2.3   # 1.1.3 (released) + 1 feature (#1807), 1 bug (#552)\n"
                "b 1.2.0   # 1.1.3 (released) + 1 feature (#1807): minor\n"
                "c 1.1.4   # 1.1.3 (released) + 2 bugs\n"
                "d 1.2.0   # 1.1.3 (released) + 1 bug\n"
                "e 9.9.9   # older count, not checked\n")
        self.assertEqual([m.split(":")[0] for m in wrong_steps(text)], ["a", "d"])


if __name__ == "__main__":
    unittest.main()
