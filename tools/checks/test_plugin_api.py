"""Tests for plugin_api.py (#1048): which changes count as a break, what an accepted break needs, and the list of packages."""
import hashlib
import tomllib
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from tempfile import TemporaryDirectory

import common
import plugin_api


def change(*types):
    """japicmp's note of a change; an addition is one that breaks nothing."""
    return "<compatibilityChanges>" + "".join(
        f'<compatibilityChange binaryCompatible="{str(t == "METHOD_NEW_DEFAULT").lower()}" '
        f'sourceCompatible="{str(t == "METHOD_NEW_DEFAULT").lower()}" type="{t}"/>' for t in types) + "</compatibilityChanges>"


def cls(name, inside="", types=(), parent="java.lang.Object"):
    return (f'<class fullyQualifiedName="{name}">{change(*types)}'
            f'<superclass superclassOld="{parent}" superclassNew="{parent}">{change()}</superclass>{inside}</class>')


def method(name, *types, parameters=()):
    arguments = "".join(f'<parameter type="{p}"/>' for p in parameters)
    return f'<methods><method name="{name}">{change(*types)}<parameters>{arguments}</parameters></method></methods>'


class BreaksTest(unittest.TestCase):
    def found(self, *classes, packages=("a", "b")):
        return plugin_api.breaks(ET.fromstring("<japicmp><classes>" + "".join(classes) + "</classes></japicmp>"), set(packages))

    def test_a_removed_method_names_its_parameters(self):
        self.assertEqual(self.found(cls("a.A", method("go", "METHOD_REMOVED", parameters=("int", "java.lang.String")))),
                         {"a.A.go(int, java.lang.String)": "the method is gone"})

    def test_an_addition_is_no_break(self):
        self.assertEqual(self.found(cls("a.A", method("go", "METHOD_NEW_DEFAULT"))), {})

    def test_fields_constructors_and_parents_count(self):
        inside = (f'<fields><field name="F">{change("FIELD_REMOVED")}</field></fields>'
                  f'<constructors><constructor name="A">{change("CONSTRUCTOR_REMOVED")}<parameters/></constructor></constructors>'
                  f'<interfaces><interface fullyQualifiedName="x.I">{change("INTERFACE_REMOVED")}</interface></interfaces>')
        self.assertEqual(self.found(cls("a.A", inside)), {"a.A.F": "the field is gone", "a.A.A()": "the constructor is gone",
                                                          "a.A": "interface removed"})

    def test_a_removed_class_is_told_once(self):
        self.assertEqual(self.found(cls("a.A", method("go", "METHOD_REMOVED"), ["CLASS_REMOVED"])), {"a.A": "the class is gone"})

    def test_a_package_that_plugins_dont_use_is_free(self):
        self.assertEqual(self.found(cls("c.C", types=["CLASS_REMOVED"]), cls("a.deep.D", types=["CLASS_REMOVED"])), {})

    def test_a_nested_class_belongs_to_its_package(self):
        self.assertEqual(list(self.found(cls("a.A$B", types=["CLASS_REMOVED"]))), ["a.A$B"])

    def test_a_break_isnt_told_again_for_each_subclass(self):
        base = cls("a.A", method("go", "METHOD_REMOVED"))
        lower = [cls("b.B", types=["METHOD_REMOVED_IN_SUPERCLASS"], parent="a.A"),
                 cls("b.C", types=["METHOD_REMOVED_IN_SUPERCLASS"], parent="b.B")]
        self.assertEqual(list(self.found(base, *lower)), ["a.A.go()"])

    def test_but_it_is_when_the_parent_is_outside_the_list(self):
        found = self.found(cls("c.C", method("go", "METHOD_REMOVED")), cls("a.A", types=["METHOD_REMOVED_IN_SUPERCLASS"], parent="c.C"))
        self.assertEqual(list(found), ["a.A"])


class ExtensionPointsTest(unittest.TestCase):
    def found(self, new):
        old = '<plugin><extension-point id="P"><parameter-def id="class"/><parameter-def id="x" multiplicity="none-or-one"/></extension-point></plugin>'
        return plugin_api.extension_breaks(old, f"<plugin>{new}</plugin>")

    def test_gone_or_newly_needed_breaks(self):
        self.assertEqual(self.found(""), {"extension point P": "it is gone"})
        self.assertEqual(self.found('<extension-point id="P"><parameter-def id="class"/><parameter-def id="y"/></extension-point>'),
                         {"extension point P, parameter x": "it is gone", "extension point P, parameter y": "every plug-in must now give it"})

    def test_a_new_optional_parameter_and_a_new_point_are_fine(self):
        self.assertEqual(self.found('<extension-point id="Q"/><extension-point id="P"><parameter-def id="class"/>'
                                    '<parameter-def id="x" multiplicity="any"/><parameter-def id="z" multiplicity="none-or-many"/></extension-point>'), {})


class VerdictTest(unittest.TestCase):
    CONFIG = {"baseline": "4.54.0", "next": "5.0.0", "accepted": [{"break": "a.A.go()", "why": "gone", "issue": 7, "instead": "run()"}]}

    def test_an_accepted_break_passes_and_another_fails(self):
        self.assertEqual(plugin_api.verdict({"a.A.go()": "gone"}, self.CONFIG), [])
        self.assertEqual(plugin_api.verdict({"a.A.go()": "gone", "a.B": "gone"}, self.CONFIG), ["breaks plug-ins: a.B (gone)"])

    def test_an_accepted_break_needs_an_issue_and_a_break(self):
        self.assertEqual(len(plugin_api.verdict({}, self.CONFIG)), 1)
        self.assertEqual(plugin_api.verdict({"a.B": "gone"}, self.CONFIG | {"accepted": [{"break": "a.B", "why": "gone"}]}), ["accepted without an issue: a.B"])

    def test_an_accepted_break_doesnt_cover_a_worse_one(self):
        config = self.CONFIG | {"accepted": [{"break": "a.A.go()", "why": "it returns another type", "issue": 7}]}
        self.assertEqual(plugin_api.verdict({"a.A.go()": "it returns another type"}, config), [])
        self.assertEqual(plugin_api.verdict({"a.A.go()": "the method is gone"}, config),
                         ["accepted for another reason: a.A.go() (accepted: it returns another type; now: the method is gone)"])
        del config["accepted"][0]["why"]
        self.assertIn("no `why` given", plugin_api.verdict({"a.A.go()": "the method is gone"}, config)[0])

    def test_the_same_major_can_accept_nothing(self):
        self.assertEqual(len(plugin_api.verdict({"a.A.go()": "gone"}, self.CONFIG | {"baseline": "5.0.0", "next": "5.1.0"})), 1)

    def test_the_table_has_what_the_guide_needs(self):
        text = plugin_api.table({"a.A.go()": "the method is gone", "a.B": "the class is gone"}, self.CONFIG)
        self.assertIn("| `a.A.go()` | the method is gone | run() | #7 |", text)
        self.assertIn("| `a.B` | the class is gone |  | **not accepted** |", text)
        self.assertEqual(plugin_api.table({}, self.CONFIG), "### Plug-in API against 4.54.0: 0 breaks\n")


class PackagesTest(unittest.TestCase):
    def test_imports_full_names_wildcards_and_nested_classes(self):
        core = {"unbbayes.prs.Node", "unbbayes.gui.Window", "unbbayes.io.Reader", "unbbayes.util.Debug"}
        text = "import unbbayes.prs.Node.Kind; import unbbayes.gui.*; import unbbayes.mine.Own; class X { unbbayes.io.Reader r; }"
        self.assertEqual(plugin_api.used_packages({"X.java": text}, core),
                         {"unbbayes.prs": "X.java", "unbbayes.gui": "X.java", "unbbayes.io": "X.java"})

    def test_the_list_fits_the_tree(self):
        self.assertEqual(plugin_api.unlisted(set(tomllib.loads(plugin_api.CONFIG.read_text())["packages"])), [])

    def test_a_missing_and_an_extra_package_are_found(self):
        listed = set(tomllib.loads(plugin_api.CONFIG.read_text())["packages"])
        problems = plugin_api.unlisted((listed - {"unbbayes.prs"}) | {"unbbayes.nowhere"})
        self.assertEqual(len(problems), 2)
        self.assertIn("unbbayes.prs is used by", problems[0])


class FetchTest(unittest.TestCase):
    def test_takes_the_next_address_and_refuses_other_content(self):
        with TemporaryDirectory() as folder:
            good, bad = Path(folder, "good"), Path(folder, "bad")
            good.write_bytes(b"jar")
            bad.write_bytes(b"other")
            sha = hashlib.sha256(b"jar").hexdigest()
            self.assertEqual(plugin_api.fetch([Path(folder, "none").as_uri(), bad.as_uri(), good.as_uri()], sha, 0), b"jar")
            with self.assertRaisesRegex(SystemExit, "other content"):
                plugin_api.fetch([bad.as_uri()], sha, 0)


class WorkflowTest(unittest.TestCase):
    def test_ci_runs_both_commands(self):
        flows = common.ROOT / ".github" / "workflows"
        self.assertIn("tools/checks/plugin_api.py compare --jar", (flows / "build.yml").read_text())
        self.assertIn("tools/checks/plugin_api.py packages", (flows / "checks.yml").read_text())


if __name__ == "__main__":
    unittest.main()
