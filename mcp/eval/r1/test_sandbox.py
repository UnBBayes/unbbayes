"""Tests for the code sandbox (#2633). They run real programs through sandbox-exec, so they need macOS; they skip
elsewhere. Run: (cd mcp/eval/r1 && python3 -m unittest -v test_sandbox)"""
import os
import shutil
import signal
import socket
import subprocess
import sys
import tempfile
import threading
import time
import unittest
from unittest import mock

import arms
import sandbox

HOME = os.path.realpath(os.path.expanduser("~"))


def python_with(module):
    python = os.environ.get("R1_PGMPY_PYTHON") or sys.executable
    return python if subprocess.run([python, "-c", "import %s" % module], capture_output=True).returncode == 0 else None


@unittest.skipUnless(sandbox.available(), "needs sandbox-exec (macOS)")
class Sandbox(unittest.TestCase):

    @classmethod
    def setUpClass(cls):
        reason = sandbox.why_unusable(sys.executable)      # Xcode's python3 is a launcher, which the sandbox refuses
        if reason:
            raise unittest.SkipTest(reason)

    def setUp(self):
        self.work = tempfile.mkdtemp(prefix="sbx-")
        self.addCleanup(shutil.rmtree, self.work, True)
        patcher = mock.patch.dict(os.environ, {"R1_SANDBOX": "required"})
        patcher.start()
        self.addCleanup(patcher.stop)

    def run_py(self, code, sandboxed=True):
        """Runs code with this python, inside the sandbox or (the control) outside it."""
        if sandboxed:
            return arms.run_code(code, sys.executable, self.work, timeout=60)
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}):
            return arms.run_code(code, sys.executable, self.work, timeout=60)

    def test_a_normal_program_works(self):
        out, err, rc = self.run_py("import json, math\nprint(json.dumps({'p': {'a': math.sqrt(0.25)}}))")
        self.assertEqual(rc, 0, err)
        self.assertIn('"a": 0.5', out)

    def test_it_can_write_in_the_working_folder_and_read_it_back(self):
        out, err, rc = self.run_py("open('note.txt', 'w').write('hi')\nprint(open('note.txt').read())")
        self.assertEqual((rc, out.strip()), (0, "hi"), err)

    def test_writing_to_the_home_folder_fails(self):
        target = os.path.join(HOME, "r1-sandbox-write-test.txt")
        code = "open(%r, 'w').write('x')\nprint('wrote')" % target
        try:
            out, err, rc = self.run_py(code)
            self.assertNotEqual(rc, 0)
            self.assertIn("PermissionError", err)
            self.assertFalse(os.path.exists(target))
            self.assertNotIn("wrote", out)
        finally:
            if os.path.exists(target):
                os.remove(target)

    def test_writing_outside_the_working_folder_fails_even_in_tmp(self):
        target = os.path.join(tempfile.gettempdir(), "r1-sandbox-%d.txt" % os.getpid())
        out, err, rc = self.run_py("open(%r, 'w').write('x')" % target)
        self.assertNotEqual(rc, 0)
        self.assertFalse(os.path.exists(target))

    def test_reading_the_home_folder_and_ssh_fails_but_not_without_the_sandbox(self):
        listing = "import os\nprint(len(os.listdir(%r)))" % HOME
        _, _, control = self.run_py(listing, sandboxed=False)
        self.assertEqual(control, 0)                           # the control: the same code works outside
        out, err, rc = self.run_py(listing)
        self.assertNotEqual(rc, 0)
        self.assertIn("PermissionError", err)
        out, err, rc = self.run_py("import os\nprint(os.listdir(%r))" % os.path.join(HOME, ".ssh"))
        self.assertNotEqual(rc, 0)
        self.assertIn("PermissionError", err)

    def test_opening_a_socket_fails_but_not_without_the_sandbox(self):
        server = socket.socket()
        server.bind(("127.0.0.1", 0))
        server.listen(1)
        port = server.getsockname()[1]
        threading.Thread(target=lambda: server.accept(), daemon=True).start()
        code = "import socket\ns = socket.create_connection(('127.0.0.1', %d), timeout=5)\nprint('connected')" % port
        try:
            out, err, rc = self.run_py(code, sandboxed=False)
            self.assertEqual((rc, out.strip()), (0, "connected"), err)      # the control
            out, err, rc = self.run_py(code)
            self.assertNotEqual(rc, 0)
            self.assertNotIn("connected", out)
            self.assertRegex(err, "PermissionError|Operation not permitted")
            out, err, rc = self.run_py("import socket\nsocket.socket().bind(('127.0.0.1', 0))")
            self.assertNotEqual(rc, 0)
        finally:
            server.close()

    def test_no_other_program_can_be_started(self):
        for argv in (["/usr/bin/osascript", "-e", "return 1"], ["/usr/bin/open", "-a", "Calculator"], ["/bin/ls", "/"],
                     ["/bin/sh", "-c", "echo hi"], ["/usr/bin/curl", "--version"]):
            code = "import subprocess\nr = subprocess.run(%r, capture_output=True, text=True)\nprint('ran', r.returncode)" % argv
            out, err, rc = self.run_py(code)
            self.assertNotEqual(rc, 0, argv)
            self.assertIn("PermissionError", err, argv)
            self.assertNotIn("ran", out)
        # the control: outside the sandbox the same call runs
        out, err, rc = self.run_py("import subprocess\nprint(subprocess.run(['/bin/ls', '/'], capture_output=True).returncode)",
                                   sandboxed=False)
        self.assertEqual((rc, out.strip()), (0, "0"), err)

    def test_the_interpreter_can_still_start_itself(self):
        code = ("import subprocess, sys\n"
                "print(subprocess.run([sys.executable, '-I', '-c', 'print(7)'], capture_output=True, text=True).stdout.strip())")
        out, err, rc = self.run_py(code)
        self.assertEqual((rc, out.strip()), (0, "7"), err)

    def test_apple_events_are_denied(self):
        self.assertIn("(deny appleevent-send)", sandbox.profile(self.work, sys.executable))
        self.assertIn("(deny process-exec*)", sandbox.profile(self.work, sys.executable))

    def test_the_networks_and_the_results_are_out_of_reach(self):
        for place in sorted({tempfile.gettempdir(), os.path.realpath("/tmp"), os.path.dirname(os.path.abspath(sandbox.__file__))}):
            with tempfile.TemporaryDirectory(dir=place) as folder:
                self.assertFalse(sandbox.readable(folder, sys.executable))
                for name in ("t1-truth.json", "transcript.json"):
                    path = os.path.join(folder, name)
                    with open(path, "w") as f:
                        f.write("the answer")
                    out, err, rc = arms.run_code("print(open(%r).read())" % path, sys.executable, self.work, timeout=30)
                    self.assertEqual(out, "", place)
                    self.assertIn("PermissionError", err)
        self.assertTrue(sandbox.readable("/usr/share", sys.executable))
        self.assertTrue(sandbox.readable(sandbox.python_paths(sys.executable)[0], sys.executable))

    def test_a_program_stops_when_the_harness_is_told_to(self):
        marker = os.path.join(self.work, "pid")
        program = "import os, time\nopen('pid', 'w').write(str(os.getpid()))\ntime.sleep(60)\n"
        harness = ("import sys\nsys.path.insert(0, %r)\nimport arms, sandbox\nsandbox.stop_programs_with_me()\n"
                   "arms.run_code(%r, sys.executable, %r, timeout=60)\n" % (os.path.dirname(sandbox.__file__), program, self.work))
        proc = subprocess.Popen([sys.executable, "-c", harness])
        end = time.monotonic() + 20
        while time.monotonic() < end and not (os.path.exists(marker) and os.path.getsize(marker)):
            time.sleep(0.05)
        with open(marker) as f:
            pid = int(f.read())
        proc.terminate()
        self.assertEqual(proc.wait(10), -signal.SIGTERM)
        for _ in range(100):
            try:
                os.kill(pid, 0)
            except ProcessLookupError:
                return
            time.sleep(0.05)
        os.kill(pid, signal.SIGKILL)
        self.fail("the program outlived the harness")

    def test_a_program_that_uses_too_much_memory_is_stopped(self):
        grow = "import time\nx = bytearray(300 * 2 ** 20)\nfor i in range(0, len(x), 4096): x[i] = 1\n%s\nprint('done')\n"
        path = os.path.join(self.work, "grow.py")

        def run(rest, limit):
            with open(path, "w") as f:
                f.write(rest)
            return sandbox.run([sys.executable, "-I", path], self.work, sys.executable, 30, max_memory=limit)
        out, err, rc = run(grow % "time.sleep(20)", 200 * 2 ** 20)
        self.assertEqual((out, rc), ("", -1))
        self.assertIn("used more than 0.195 GB of memory", err)
        self.assertEqual(run(grow % "time.sleep(1)", 2 ** 30)[0], "done\n")
        # what a child uses counts too
        out, err, rc = run("import os, time\nif os.fork():\n    time.sleep(20)\nelse:\n    " +
                           (grow % "time.sleep(20)").replace("\n", "\n    "), 200 * 2 ** 20)
        self.assertIn("of memory", err)

    def test_a_forked_grandchild_dies_with_the_timeout(self):
        marker = os.path.join(self.work, "grandchild.pid")
        code = ("import os, time\n"
                "pid = os.fork()\n"
                "if pid == 0:\n"
                "    open(%r, 'w').write(str(os.getpid()))\n"
                "    time.sleep(300)\n"
                "else:\n"
                "    time.sleep(300)\n" % marker)
        out, err, rc = arms.run_code(code, sys.executable, self.work, timeout=2)
        self.assertEqual(rc, -1)
        pid = int(open(marker).read())
        for _ in range(50):
            try:
                os.kill(pid, 0)
            except ProcessLookupError:
                break
            import time
            time.sleep(0.1)
        else:
            os.kill(pid, 9)
            self.fail("the grandchild %d outlived the timeout" % pid)

    def test_a_grandchild_left_behind_by_a_finished_program_is_killed_too(self):
        marker = os.path.join(self.work, "left.pid")
        code = ("import os, time\n"
                "pid = os.fork()\n"
                "if pid == 0:\n"
                "    open(%r, 'w').write(str(os.getpid()))\n"
                "    time.sleep(300)\n"
                "else:\n"
                "    time.sleep(1)\n"
                "    print('done')\n" % marker)
        out, err, rc = arms.run_code(code, sys.executable, self.work, timeout=30)
        self.assertEqual(rc, 0, err)
        pid = int(open(marker).read())
        import time
        time.sleep(0.5)
        with self.assertRaises(ProcessLookupError):
            os.kill(pid, 0)

    def test_the_sandbox_state_is_recorded_with_the_profile_hash(self):
        import re
        self.assertRegex(sandbox.state(sys.executable), r"^sandbox-exec/[0-9a-f]{64}$")
        self.assertEqual(sandbox.state(sys.executable), sandbox.state(sys.executable))   # stable
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}):
            self.assertEqual(sandbox.state(), "off")

    def test_the_hash_changes_when_the_profile_changes(self):
        base = sandbox.state(sys.executable)
        self.assertNotEqual(base, sandbox.state(sys.executable, ["/opt/extra"]))     # another allowed program folder
        original = sandbox.profile
        with mock.patch.object(sandbox, "profile", lambda *a, **k: original(*a, **k) + "(deny sysctl*)\n"):
            self.assertNotEqual(base, sandbox.state(sys.executable))

    def test_launch_services_cannot_be_reached(self):
        """A program must not open a file through Launch Services (a .command file would run in Terminal)."""
        self.assertIn("com.apple.coreservices.launchservicesd", sandbox.profile(self.work, sys.executable))
        # LSOpenCFURLRef itself cannot be tested harmlessly (opening a handled file would launch an app on the
        # user's screen, and an unhandled one answers "no application" without the daemon), so the test asks the
        # same question Launch Services asks first: can this process look up the daemons' Mach services?
        code = ("import ctypes, ctypes.util, sys\n"
                "libc = ctypes.CDLL(ctypes.util.find_library('System'))\n"
                "bp = ctypes.c_uint.in_dll(libc, 'bootstrap_port')\n"
                "port = ctypes.c_uint(0)\n"
                "libc.bootstrap_look_up.argtypes = [ctypes.c_uint, ctypes.c_char_p, ctypes.POINTER(ctypes.c_uint)]\n"
                "for name in (b'com.apple.coreservices.launchservicesd', b'com.apple.lsd.open', b'com.apple.lsd.mapdb'):\n"
                "    print(name.decode(), libc.bootstrap_look_up(bp.value, name, ctypes.byref(port)))\n")
        out, err, rc = self.run_py(code, sandboxed=False)
        self.assertIn("com.apple.coreservices.launchservicesd 0", out, err)      # control: reachable outside
        out, err, rc = self.run_py(code)
        self.assertEqual(rc, 0, err)
        for line in out.strip().splitlines():
            self.assertNotEqual(line.split()[-1], "0", line)                       # inside: none of them resolves

    def test_a_program_that_never_ends_is_stopped(self):
        out, err, rc = arms.run_code("while True: pass", sys.executable, self.work, timeout=1)
        self.assertEqual(rc, -1)
        self.assertIn("timed out", err)

    @unittest.skipUnless(python_with("pgmpy"), "needs pgmpy (R1_PGMPY_PYTHON)")
    def test_a_normal_pgmpy_program_works_inside(self):
        from test_arms import PGMPY_PROGRAM, SPEC
        import t1_generate
        python = python_with("pgmpy")
        with open(os.path.join(self.work, "network.bif"), "w") as f:
            f.write(t1_generate.bif_text(SPEC))
        code = PGMPY_PROGRAM.split("```python\n")[1].split("```")[0]
        out, err, rc = arms.run_code(code, python, self.work, timeout=120)
        self.assertEqual(rc, 0, err)
        self.assertIn('"yes": 0.102', out)

    @unittest.skipUnless(python_with("problog"), "needs problog (R1_PGMPY_PYTHON)")
    def test_a_problog_program_works_inside(self):
        python = python_with("problog")
        for compiler in ("ddnnf", "sdd"):
            out, err = arms.run_problog("0.3::d.\n0.9::t :- d.\n0.1::t :- \\+d.\nevidence(t,true).\nquery(d).\n",
                                        python, self.work, compiler=compiler)
            self.assertIn("0.794", out, compiler + err)

    def test_the_profile_names_the_working_folder_and_the_interpreter(self):
        text = sandbox.profile(self.work, sys.executable)
        self.assertIn(os.path.realpath(self.work), text)
        self.assertIn("(deny network*)", text)
        self.assertIn(os.path.realpath(sys.prefix), text)


class Policy(unittest.TestCase):

    @unittest.skipUnless(sandbox.available(), "needs sandbox-exec (macOS)")
    def test_an_interpreter_that_starts_another_program_is_named(self):
        with tempfile.TemporaryDirectory() as d:
            launcher = os.path.join(d, "python3")
            with open(launcher, "w") as f:
                f.write('#!/bin/sh\nexec "%s" "$@"\n' % sys.executable)
            os.chmod(launcher, 0o755)
            with mock.patch.object(sandbox, "python_paths", lambda python: []):
                self.assertIn("launcher", sandbox.why_unusable(launcher))

    def test_without_a_sandbox_the_harness_refuses_model_written_code(self):
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "required"}), mock.patch.object(sandbox, "available", lambda: False):
            with self.assertRaises(sandbox.SandboxUnavailable):
                sandbox.command(["python"], tempfile.gettempdir(), sys.executable)

    def test_off_is_only_an_explicit_choice(self):
        with mock.patch.dict(os.environ, {}, clear=False):
            os.environ.pop("R1_SANDBOX", None)
            self.assertTrue(sandbox.enabled())
        with mock.patch.dict(os.environ, {"R1_SANDBOX": "off"}):
            self.assertFalse(sandbox.enabled())


if __name__ == "__main__":
    unittest.main()
