"""Tests for security_manager.py (#1437): calls and settings are found, comments are not, exceptions expire."""
import unittest

import common
import security_manager as sm


class SecurityManagerTest(unittest.TestCase):
    def found(self, text, path="src/main/java/A.java"):
        return [(line, what) for line, what in sm.scan(path, text)]

    def test_calls_are_found_with_their_line(self):
        self.assertEqual(self.found("class A {\n  void a() { System.setSecurityManager(null); }\n}"),
                         [(2, "setSecurityManager")])
        self.assertEqual(self.found("Object o = System.getSecurityManager();"), [(1, "getSecurityManager")])
        self.assertEqual(self.found("class A extends SecurityManager {}"), [(1, "SecurityManager")])
        self.assertEqual(self.found("import java.security.AccessController;"), [(1, "AccessController")])

    def test_comments_and_messages_are_not_calls(self):
        self.assertEqual(self.found("// System.setSecurityManager(null)\n/** {@link SecurityManager} */\n"
                                    'String s = "Felix would call setSecurityManager";'), [])

    def test_a_comment_mark_or_a_quote_inside_a_literal_hides_nothing(self):
        self.assertEqual(self.found('String u = "http://x"; System.setSecurityManager(null);'),
                         [(1, "setSecurityManager")])
        self.assertEqual(self.found("char c = '\"'; System.setSecurityManager(null); char d = '\"';"),
                         [(1, "setSecurityManager")])

    def test_a_text_block_hides_nothing_after_it(self):
        block = 'String s = """\n  /* "quoted" \\""" SecurityManager\n  """;\n'
        self.assertEqual(self.found(block), [])
        self.assertEqual(self.found(block + "AccessController x; /* */"), [(4, "AccessController")])

    def test_line_numbers_survive_a_block_comment(self):
        self.assertEqual(self.found("/* a\n b\n*/\nAccessController x;"), [(4, "AccessController")])

    def test_settings_are_found_in_java_strings_and_launch_files(self):
        option = "-Djava.security." + "manager=X"
        self.assertEqual(self.found(f'"{option}"'), [(1, "java.security.manager")])
        self.assertEqual(self.found(f"// {option}"), [])
        self.assertEqual(self.found(f"#!/bin/sh\njava {option} -jar a.jar", "a.sh"), [(2, "java.security.manager")])
        self.assertEqual(self.found("org.osgi.framework.security=osgi", "a.properties"),
                         [(1, "org.osgi.framework.security")])

    def test_only_listed_files_are_exceptions_and_an_unneeded_one_is_reported(self):
        texts = {"A.java": "SecurityManager a;", "B.java": "SecurityManager b;", "C.java": "int c;", "d.md": "SecurityManager"}
        problems = sm.check(list(texts), ["B.java", "C.java"], texts.get)
        self.assertEqual([(p, line) for p, line, _ in problems], [("A.java", 1), ("tools/checks/allowlist.toml", 0)])
        self.assertIn("C.java", problems[1][2])

    def test_the_repository_is_clean(self):
        allowed = common.load_allowlist("security_manager")["files"]
        self.assertEqual(sm.check(common.tracked_files(), allowed), [])


if __name__ == "__main__":
    unittest.main()
