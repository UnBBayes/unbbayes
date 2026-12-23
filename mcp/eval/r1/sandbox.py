"""A real sandbox for the arms that run model-written code (#2633): pgmpy-code, stdlib-code, problog and
pgmpy-code-no-repair (PREREGISTRATION-R1.md section 3: "a Python sandbox").

On macOS the program runs under `sandbox-exec` with a profile that
- denies all network access (sockets, including to localhost);
- denies every write except inside the working folder (and /dev/null);
- denies reading anything under /Users except the working folder and the folders the Python interpreter itself
  needs (its prefix, its base prefix, its site-packages): so the contents of ~/.ssh, ~/.aws, the home folder and other
  projects are unreadable. (File names and sizes can still be stat'ed: the profile denies reading data, not metadata,
  because the interpreter has to walk the path to its own files.)
HOME and TMPDIR point into the working folder. The process still runs as the user, so this limits what the code
can reach on this machine; it is not a defence against a kernel exploit. sandbox-exec is deprecated by Apple but
is what the run machine has. Without it (other systems) `SandboxUnavailable` is raised: the harness refuses to
run model-written code unsandboxed unless R1_SANDBOX=off is set, which only tests do.
"""
import os
import shutil
import subprocess

SANDBOX_EXEC = "/usr/bin/sandbox-exec"


class SandboxUnavailable(RuntimeError):
    pass


def enabled():
    """True unless R1_SANDBOX=off (the offline tests, which run harmless stub programs)."""
    return os.environ.get("R1_SANDBOX", "required") != "off"


def available():
    return os.path.exists(SANDBOX_EXEC)


_python_paths = {}


def python_paths(python):
    """The folders a Python interpreter reads itself: prefix, base prefix, site-packages, its own directory."""
    if python not in _python_paths:
        out = subprocess.run([python, "-I", "-c",
                              "import sys, site, os\n"
                              "print('\\n'.join([sys.prefix, sys.base_prefix, os.path.dirname(os.path.realpath(sys.executable))]"
                              " + site.getsitepackages()))"],
                             capture_output=True, text=True, check=True)
        _python_paths[python] = sorted({os.path.realpath(p) for p in out.stdout.split("\n") if p.strip()})
    return _python_paths[python]


def quote(path):
    return '"%s"' % path.replace("\\", "\\\\").replace('"', '\\"')


def profile(workdir, python):
    work = os.path.realpath(workdir)
    reads = "\n".join("(allow file-read-data (subpath %s))" % quote(p) for p in [work] + python_paths(python))
    return """(version 1)
(allow default)
(deny network*)
(deny file-write*)
(allow file-write* (subpath %s) (literal "/dev/null") (literal "/dev/dtracehelper"))
(deny file-read-data (subpath "/Users"))
%s
""" % (quote(work), reads)


def command(argv, workdir, python):
    """The command line that runs argv inside the sandbox (raises SandboxUnavailable where there is none)."""
    if not available():
        raise SandboxUnavailable("no sandbox here (sandbox-exec is macOS only); run the harness on the run machine, or "
                                 "set R1_SANDBOX=off for harmless programs only")
    path = os.path.join(workdir, ".sandbox.sb")
    with open(path, "w") as f:
        f.write(profile(workdir, python))
    return [SANDBOX_EXEC, "-f", path] + list(argv)


def run(argv, workdir, python, timeout):
    """Runs argv in workdir, sandboxed unless R1_SANDBOX=off; HOME and TMPDIR are the working folder.
    Returns (stdout, stderr, returncode); a timeout is (\"\", message, -1)."""
    env = {"PATH": "/usr/bin:/bin", "HOME": workdir, "TMPDIR": workdir}
    full = command(argv, workdir, python) if enabled() else list(argv)
    try:
        out = subprocess.run(full, capture_output=True, text=True, timeout=timeout, cwd=workdir, env=env)
        return out.stdout, out.stderr, out.returncode
    except subprocess.TimeoutExpired:
        return "", "timed out after %d s" % timeout, -1
