"""A real sandbox for the arms that run model-written code (#2633): pgmpy-code, stdlib-code, problog and
pgmpy-code-no-repair (PREREGISTRATION-R1.md section 3: "a Python sandbox").

On macOS the program runs under `sandbox-exec` with a profile that
- denies all network access (sockets, including to localhost);
- denies every write except inside the working folder (and /dev/null);
- denies sending Apple events (so `osascript` or `open` cannot make Terminal or another app run commands outside the
  sandbox) and allows executing only the Python interpreter itself: a program cannot start `osascript`, `open`,
  `curl`, a shell or any other binary;
- denies reading anything under /Users, the temporary folders and /Volumes (HIDDEN) except the working folder and the
  folders the Python interpreter itself needs (its prefix, its base prefix, its site-packages): so the contents of ~/.ssh, ~/.aws, the home folder and other
  projects are unreadable. (File names and sizes can still be stat'ed: the profile denies reading data, not metadata,
  because the interpreter has to walk the path to its own files.)
- denies looking up the Launch Services daemons (com.apple.coreservices.launchservicesd, com.apple.lsd.*), so a
  program cannot write a .command file and ask Launch Services to open it in Terminal.
A program that uses more than MAX_MEMORY, with everything in its process group, is stopped like one that runs too long.
This is not a full jail: the profile starts from allow-default and denies what is listed here, so anything not listed
is still allowed. Treat it as a guard against a model's honest mistakes and obvious misbehaviour, not as protection
from a determined attacker. Use a real interpreter path (not a pyenv/uv shim named python3): the profile allows
executing only that file, so a shim fails closed.
HOME and TMPDIR point into the working folder. The process still runs as the user, so this limits what the code
can reach on this machine; it is not a defence against a kernel exploit. sandbox-exec is deprecated by Apple but
is what the run machine has. Without it (other systems) `SandboxUnavailable` is raised: the harness refuses to
run model-written code unsandboxed unless R1_SANDBOX=off is set, which only tests do.
"""
import ctypes
import hashlib
import os
import signal
import subprocess
import sys
import tempfile
import time

SANDBOX_EXEC = "/usr/bin/sandbox-exec"
HIDDEN = ("/Users", "/Volumes", "/private/tmp", "/private/var/folders", "/private/var/tmp")      # a program can't read these
MAX_MEMORY = 16 * 2 ** 30        # bytes for a program and everything it starts, the same for every code arm (#2853)
MEMORY_CHECK = 0.25              # seconds between two looks at the memory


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


def profile(workdir, python, exec_subpaths=()):
    """The sandbox-exec profile. Executing is allowed only for the interpreter's own file (its real path and the
    path it was started by); Apple events are denied; see the module docstring for the rest."""
    work = os.path.realpath(workdir)
    execs = "\n".join(["(allow process-exec (literal %s))" % quote(p)
                       for p in sorted({os.path.realpath(python), os.path.abspath(python)})]
                      + ["(allow process-exec (subpath %s))" % quote(os.path.realpath(p)) for p in exec_subpaths])
    reads = "\n".join("(allow file-read-data (subpath %s))" % quote(p) for p in [work] + python_paths(python))
    return """(version 1)
(allow default)
(deny network*)
(deny appleevent-send)
(deny mach-lookup (global-name "com.apple.coreservices.launchservicesd") (global-name-regex #"^com\\.apple\\.lsd\\."))
(deny process-exec*)
%s
(deny file-write*)
(allow file-write* (subpath %s) (literal "/dev/null") (literal "/dev/dtracehelper"))
(deny file-read-data %s)
%s
""" % (execs, quote(work), " ".join("(subpath %s)" % quote(p) for p in HIDDEN), reads)


def inside(path, folders):
    return any(os.path.commonpath([path, f]) == f for f in folders)


def readable(folder, python):
    """Whether a program in the sandbox could read what is in this folder, for the runner to refuse it: the networks'
    folder holds the answers, and the results folder earlier transcripts."""
    path = os.path.realpath(folder)
    return not inside(path, HIDDEN) or inside(path, python_paths(python))


def command(argv, workdir, python, exec_subpaths=()):
    """The command line that runs argv inside the sandbox (raises SandboxUnavailable where there is none)."""
    if not available():
        raise SandboxUnavailable("no sandbox here (sandbox-exec is macOS only); run the harness on the run machine, or "
                                 "set R1_SANDBOX=off for harmless programs only")
    path = os.path.join(workdir, ".sandbox.sb")
    with open(path, "w") as f:
        f.write(profile(workdir, python, exec_subpaths))
    return [SANDBOX_EXEC, "-f", path] + list(argv)


_usable = {}


def why_unusable(python):
    """None when `python` can run a program inside the sandbox, else the reason.

    Xcode's /usr/bin/python3 is a launcher: it starts a second program, the real interpreter, which the profile
    refuses. Every program of a code arm would then fail, and look like the model's mistake (#2853)."""
    if python not in _usable:
        with tempfile.TemporaryDirectory(prefix="sbx-probe-") as work:
            argv = command([python, "-I", "-c", "print('ready')"], work, python)
            done = subprocess.run(argv, capture_output=True, text=True, cwd=work, timeout=60,
                                  env={"PATH": "/usr/bin:/bin", "HOME": work, "TMPDIR": work})
        _usable[python] = None if done.stdout.strip() == "ready" else (
            "%s does not run inside the sandbox: it is probably a launcher (Xcode's python3, a pyenv or uv shim) that "
            "starts another program; name the real interpreter (%s)" % (python, done.stderr.strip()[-200:]))
    return _usable[python]


def state(python=None, exec_subpaths=()):
    """What a result line records for a code arm: "sandbox-exec/<sha256 of the profile>" when programs run
    sandboxed (the profile with a fixed placeholder for the working folder, so the hash changes only when the
    rules, the interpreter or the allowed folders change), "off" when not (validate_line refuses that)."""
    if not enabled():
        return "off"
    text = profile("/WORKDIR", python or sys.executable, exec_subpaths)
    return "sandbox-exec/" + hashlib.sha256(text.encode()).hexdigest()


def group_memory(pgid):
    """Bytes of memory that a process group uses (macOS's footprint, which counts compressed pages too), or 0 where the
    system does not say."""
    try:
        lib = ctypes.CDLL("/usr/lib/libproc.dylib")
    except OSError:
        return 0
    pids = (ctypes.c_int * 4096)()
    size = lib.proc_listpids(2, ctypes.c_uint32(pgid), pids, ctypes.sizeof(pids))           # 2: PROC_PGRP_ONLY
    total, info = 0, (ctypes.c_uint64 * 64)()
    for pid in pids[:max(size, 0) // ctypes.sizeof(ctypes.c_int)]:
        if pid and lib.proc_pid_rusage(pid, 0, ctypes.byref(info)) == 0:                    # 0: rusage_info_v0
            total += info[9]                                                                # after a 16-byte uuid: ri_phys_footprint
    return total


_running = set()                 # the process groups of the programs that run now


def stop_programs_with_me():
    """For a command's main(): when the harness is told to stop, its programs stop first. They have process groups of
    their own, so otherwise they would go on without a time or memory limit. (Nothing helps against SIGKILL.)"""
    def stop(number, frame):
        for pgid in list(_running):
            try:
                os.killpg(pgid, signal.SIGKILL)
            except (ProcessLookupError, PermissionError):
                pass
        signal.signal(number, signal.SIG_DFL)
        os.kill(os.getpid(), number)
    for number in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(number, stop)


def run(argv, workdir, python, timeout, exec_subpaths=(), max_memory=MAX_MEMORY):
    """Runs argv in workdir, sandboxed unless R1_SANDBOX=off; HOME and TMPDIR are the working folder.

    exec_subpaths: folders whose programs may also be started (ProbLog's compiler; see problog_bin).
    The program runs in its own process group, and the whole group is killed when it finishes or times out, so a
    grandchild it forked cannot outlive it. Its output goes to files in the working folder, so a grandchild that
    keeps the output open cannot hold the harness. Returns (stdout, stderr, returncode); a program that is stopped, for
    its time or for the memory of its whole group (checked while it runs), is ("", message, -1)."""
    env = {"PATH": "/usr/bin:/bin", "HOME": workdir, "TMPDIR": workdir}
    full = command(argv, workdir, python, exec_subpaths) if enabled() else list(argv)
    out_path, err_path = os.path.join(workdir, ".stdout"), os.path.join(workdir, ".stderr")
    with open(out_path, "w") as out_f, open(err_path, "w") as err_f:
        proc = subprocess.Popen(full, stdout=out_f, stderr=err_f, cwd=workdir, env=env, start_new_session=True)
        _running.add(proc.pid)
        stopped, end = None, time.monotonic() + timeout
        try:
            while stopped is None:
                left = end - time.monotonic()
                try:
                    proc.wait(timeout=max(0, min(left, MEMORY_CHECK)))
                    break
                except subprocess.TimeoutExpired:
                    if left <= MEMORY_CHECK:
                        stopped = "timed out after %d s" % timeout
                    elif group_memory(proc.pid) > max_memory:
                        stopped = "stopped: it used more than %.3g GB of memory" % (max_memory / 2 ** 30)
        finally:
            kill_group(proc)
            proc.wait()
            _running.discard(proc.pid)
    with open(out_path, errors="replace") as f:
        out = f.read()
    with open(err_path, errors="replace") as f:
        err = f.read()
    if stopped:
        return "", stopped, -1
    return out, err, proc.returncode


def problog_bin(python):
    """The folder of ProbLog's bundled compiler (dsharp, ...), which the problog arm may start."""
    return [os.path.join(p, "problog", "bin") for p in python_paths(python) if p.endswith("site-packages")]


def kill_group(proc):
    try:
        os.killpg(proc.pid, signal.SIGKILL)         # the group's id is the child's pid (start_new_session)
    except (ProcessLookupError, PermissionError):
        pass
